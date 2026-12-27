#!/usr/bin/env bash
# Run with Bash, curl and jq against a test database with no concurrent writers.
# bash tests/screenings.sh            # any starting catalogue, including empty
# bash tests/screenings.sh --seeded   # also check the unmodified seed.sql dataset
set -eu

BASE_URL="${BASE_URL:-http://localhost:8080}"
BASE_URL=${BASE_URL%/}
if [[ $# -gt 1 || ( $# -eq 1 && "$1" != --seeded ) ]]; then
  echo "Usage: bash tests/screenings.sh [--seeded]" >&2
  exit 2
fi
for tool in curl jq; do
  command -v "$tool" >/dev/null || { echo "Missing dependency: $tool" >&2; exit 1; }
done

tmp=$(mktemp -d)
body="$tmp/body"
headers="$tmp/headers"
title="Screening Test ${tmp##*/} & Co"
id=""
cleanup() {
  if [[ -n "$id" ]]; then
    # Check ownership before deleting because SQLite can reuse IDs.
    if curl -fsS --max-time 10 "$BASE_URL/films/$id" |
        jq -e --arg title "$title" '.title == $title' >/dev/null; then
      curl -fsS --max-time 10 -X DELETE "$BASE_URL/films/$id" >/dev/null ||
        echo "Could not clean up film $id" >&2
    fi
  fi
  rm -rf "$tmp"
}
trap cleanup EXIT

fail() {
  echo "FAIL: $method $path — $1" >&2
  cat "$body" >&2
  echo >&2
  exit 1
}

check() {
  local expression=$1
  shift
  jq -e "$@" "$expression" "$body" >/dev/null || fail "$expression"
}

request() {
  method=$1
  path=$2
  local expected=$3 actual
  shift 3
  actual=$(curl -sS --max-time 10 -X "$method" -D "$headers" -o "$body" \
    -w '%{http_code}' "$@" "$BASE_URL$path")
  [[ "$actual" == "$expected" ]] || fail "expected $expected, got $actual"
  if [[ "$expected" == 204 ]]; then
    [[ ! -s "$body" ]] || fail "expected an empty response"
  else
    grep -qi '^Content-Type: *application/json' "$headers" || fail "expected JSON"
    if (( expected >= 400 )); then
      check '.error.code == $code and (.error.message | type == "string" and length > 0)' --argjson code "$expected"
    fi
  fi
  echo "PASS: $method $path → $actual"
}

json_request() {
  request "$1" "$2" "$3" -H 'Content-Type: application/json' --data "$4"
}

request GET /screenings 200
check '.page == 1 and .per_page == 20 and (.total | type == "number") and
       (.screenings | type == "array") and (.screenings | length) == ([20, .total] | min)'
initial=$(jq -r '.total' "$body")

if [[ ${1:-} == --seeded ]]; then
  check '.total == 30 and [.screenings[0:3][].screening_id] == [3,1,2]'
  jq '[.screenings[].screening_id]' "$body" > "$tmp/first"
  request GET '/screenings?page=2' 200
  check '.page == 2 and .total == 30 and (.screenings | length) == 10 and
         (([.screenings[].screening_id] + $first[0]) | unique | length) == 30' --slurpfile first "$tmp/first"
  request GET '/screenings?film_id=1' 200
  check '.total == 3 and [.screenings[].screening_id] == [1,6,26]'
  request GET '/screenings?venue=studio' 200
  check '.total == 9 and all(.screenings[]; .venue == "Studio A")'
  request GET '/screenings?date=2025-10-03' 200
  check '.total == 4 and [.screenings[].screening_id] == [3,1,2,4]'
  request GET '/screenings?date=2025-10-04' 200
  check '.screenings[0].screening_id == 5 and .screenings[0].screening_time == "2025-10-04T00:00:00Z"'
fi

for query in page=0 page=-1 page=abc per_page=0 per_page=101 film_id=0 film_id=abc date=2025-02-29 date=bad; do
  request GET "/screenings?$query" 400
done
request DELETE /screenings 405
grep -Eqi '^Allow: *GET, *POST[[:space:]]*$' "$headers" || fail "expected Allow: GET, POST"
request GET /screenings/0 400
request GET /screenings/abc 404

# Only create screenings on our own film. Deleting it also cleans up on failure.
json_request POST /films 201 "$(jq -nc --arg title "$title" '{title:$title, year:2020}')"
check '.title == $title and (.film_id | type == "number" and . > 0 and . == floor)' --arg title "$title"
id=$(jq -r '.film_id' "$body")
payload=$(jq -nc --argjson film "$id" \
  '{film_id:$film, venue:"  Hall A & B  ", screening_time:"2028-03-01T01:30:00.500+02:00"}')
json_request POST /screenings 201 "$payload"
check '(.screening_id | type == "number" and . > 0 and . == floor) and
       .film_id == $film and .film_title == $title and .venue == "Hall A & B" and
       .screening_time == "2028-02-29T23:30:00Z"' --argjson film "$id" --arg title "$title"
sid=$(jq -r '.screening_id' "$body")
item="/screenings/$sid"
cp "$body" "$tmp/original"
request GET "$item" 200
check '. == $original[0]' --slurpfile original "$tmp/original"
request POST "$item" 405
grep -Eqi '^Allow: *GET, *PUT, *DELETE[[:space:]]*$' "$headers" || fail "expected Allow: GET, PUT, DELETE"

for field in film_id venue screening_time; do
  incomplete=$(jq -c --arg field "$field" 'del(.[$field])' <<< "$payload")
  json_request POST /screenings 400 "$incomplete"
  json_request PUT "$item" 400 "$incomplete"
done
for change in '.film_id = "1"' '.venue = "  "' '.screening_time = "2025-02-30T12:00:00Z"' \
              '.screening_time = "2028-01-01T12:00:00"' '.screening_time = null'; do
  json_request PUT "$item" 400 "$(jq -c "$change" <<< "$payload")"
  check '.error.details | type == "array" and length > 0'
done
json_request POST /screenings 400 '{'
request GET "$item" 200
check '. == $original[0]' --slurpfile original "$tmp/original"

# A second screening at midnight tests the UTC date boundary and page ordering.
update=$(jq -c '.venue = "Studio C" | .screening_time = "2028-03-01T00:00:00Z"' <<< "$payload")
json_request POST /screenings 201 "$update"
check '.screening_id != $sid and .film_id == $film' --argjson sid "$sid" --argjson film "$id"
second=$(jq -er '.screening_id | select(type == "number" and . > 0 and . == floor)' "$body")
request GET "/screenings?film_id=$id&venue=hall%20A%20%26%20B&date=2028-02-29" 200
check '.total == 1 and .screenings == $original' --slurpfile original "$tmp/original"
request GET "/screenings?film_id=$id&per_page=1&page=2" 200
check '.page == 2 and .per_page == 1 and .total == 2 and [.screenings[].screening_id] == [$second]' --argjson second "$second"
request GET "/screenings?film_id=$id&per_page=1&page=3" 200
check '.total == 2 and .screenings == []'
request GET "/screenings?film_id=$id&date=2028-03-02" 200
check '.total == 0 and .screenings == []'

update=$(jq -c '.screening_time = "2028-03-01T17:00:00Z"' <<< "$update")
json_request PUT "$item" 200 "$update"
check '. == ($update + {screening_id:$sid, film_title:$title})' \
  --argjson update "$update" --argjson sid "$sid" --arg title "$title"
cp "$body" "$tmp/updated"
request GET "$item" 200
check '. == $updated[0]' --slurpfile updated "$tmp/updated"
request DELETE "$item" 204
request GET "$item" 404
json_request PUT "$item" 404 "$update"
request DELETE "$item" 404
request GET "/films/$id" 200
check '.title == $title' --arg title "$title"
request GET "/screenings/$second" 200

# The film deletion should cascade to the remaining screening.
request DELETE "/films/$id" 204
id=""
request GET "/screenings/$second" 404
json_request POST /screenings 404 "$payload"
request GET /screenings 200
check '.total == $initial' --argjson initial "$initial"
echo "All screening tests passed."
