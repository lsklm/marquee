#!/usr/bin/env bash
# Run with Bash, curl and jq against a test database with no concurrent writers.
# bash tests/films.sh            # any starting catalogue, including empty
# bash tests/films.sh --seeded   # also check the unmodified seed.sql dataset
set -eu

BASE_URL="${BASE_URL:-http://localhost:8080}"
BASE_URL=${BASE_URL%/}
if [[ $# -gt 1 || ( $# -eq 1 && "$1" != --seeded ) ]]; then
  echo "Usage: bash tests/films.sh [--seeded]" >&2
  exit 2
fi
for tool in curl jq; do
  command -v "$tool" >/dev/null || { echo "Missing dependency: $tool" >&2; exit 1; }
done

tmp=$(mktemp -d)
body="$tmp/body"
headers="$tmp/headers"
title="Test Film ${tmp##*/} & Co"
id=""
cleanup() {
  if [[ -n "$id" ]]; then
    # Check ownership before deleting because SQLite can reuse IDs.
    if curl -fsS --max-time 10 "$BASE_URL/films/$id" |
        jq -e --arg title "$title" '.title == $title or .title == ($title + " II")' >/dev/null; then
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

request GET /films 200
check '.page == 1 and .per_page == 20 and (.total | type == "number") and
       (.films | type == "array") and (.films | length) == ([20, .total] | min) and
       all(.films[]; has("runtime_minutes") and (has("description") | not) and (.genres | type == "array"))'
initial=$(jq -r '.total' "$body")

if [[ ${1:-} == --seeded ]]; then
  check '.total == 25 and any(.films[]; .film_id == 25 and .genres == [])'
  jq '[.films[].film_id]' "$body" > "$tmp/first"
  request GET '/films?page=2' 200
  check '.page == 2 and .total == 25 and (.films | length) == 5 and
         (([.films[].film_id] + $first[0]) | unique | length) == 25' --slurpfile first "$tmp/first"
  request GET '/films?title=alien' 200
  check '.total == 2 and ([.films[].film_id] | sort) == [7,8]'
  request GET '/films?year=2023' 200
  check '.total == 3 and ([.films[].film_id] | sort) == [1,3,22]'
  request GET '/films?genre=horror&page=2&per_page=2' 200
  check '.total == 5 and .page == 2 and .per_page == 2 and [.films[].film_id] == [8,11]'
  request GET '/films?genre=Horror&year=1982&title=Thing' 200
  check '.total == 1 and .films[0].film_id == 11 and
         [.films[0].genres[].name] == ["Horror","Science Fiction"]'
fi

for query in page=0 page=-1 page=abc per_page=0 per_page=101 year=0 year=abc; do
  request GET "/films?$query" 400
done
request DELETE /films 405
grep -Eqi '^Allow: *GET, *POST[[:space:]]*$' "$headers" || fail "expected Allow: GET, POST"

for payload in '{}' '{"title":"  ","year":2020}' '{"title":"Test"}' \
    '{"title":"Test","year":0}' '{"title":"Test","year":"2020"}' \
    '{"title":"Test","year":2020.5}' '{"title":42,"year":2020}' 'null' '{'; do
  json_request POST /films 400 "$payload"
  check '.error.details | type == "array" and length > 0'
done

encoded=$(jq -nr --arg title "$title" '$title | @uri')
request GET "/films?title=$encoded" 200
check '.total == 0 and .films == []'
payload=$(jq -nc --arg title "$title" '{title:$title, year:2020, film_id:-1, created_at:"ignored"}')

# Exercise explicit null and a supplied runtime before testing an omitted field.
for runtime in null 149; do
  json_request POST /films 201 "$(jq -c --argjson minutes "$runtime" '.runtime_minutes = $minutes' <<< "$payload")"
  id=$(jq -er '.film_id' "$body")
  check 'has("runtime_minutes") and .runtime_minutes == $minutes' --argjson minutes "$runtime"
  request GET "/films/$id" 200
  check 'has("runtime_minutes") and .runtime_minutes == $minutes' --argjson minutes "$runtime"
  request GET "/films?title=$encoded" 200
  check '.total == 1 and (.films[0] | has("runtime_minutes") and .runtime_minutes == $minutes)' \
    --argjson minutes "$runtime"
  request DELETE "/films/$id" 204
  id=""
done

json_request POST /films 201 "$payload"
check '.title == $title and (.film_id | type == "number" and . > 0 and . == floor)' --arg title "$title"
id=$(jq -r '.film_id' "$body")
check 'has("runtime_minutes") and .runtime_minutes == null'
check '.year == 2020 and has("description") and .description == null and .genres == [] and
       (.created_at | fromdateiso8601 | type == "number")'
created=$(jq -r '.created_at' "$body")
request GET "/films/$id" 200
check '.film_id == $id and .title == $title and .created_at == $created' \
  --argjson id "$id" --arg title "$title" --arg created "$created"
request GET "/films?title=$encoded&year=2020&per_page=1" 200
check '.total == 1 and .films[0].film_id == $id and (.films[0] | has("description") | not)' --argjson id "$id"
request GET "/films?title=$encoded&page=2&per_page=1" 200
check '.total == 1 and .films == []'

update=$(jq -nc --arg title "$title II" '{title:$title, year:2021, description:"Updated"}')
for field in title year description; do
  json_request PUT "/films/$id" 400 "$(jq -c --arg field "$field" 'del(.[$field])' <<< "$update")"
done
request POST "/films/$id" 405
grep -Eqi '^Allow: *GET, *PUT, *DELETE[[:space:]]*$' "$headers" || fail "expected Allow: GET, PUT, DELETE"
json_request PUT "/films/$id" 200 "$update"
check '.film_id == $id and .created_at == $created and .title == $title and
       .year == 2021 and .description == "Updated"' --argjson id "$id" --arg created "$created" --arg title "$title II"
request GET "/films/$id" 200
check '.title == $title and .description == "Updated"' --arg title "$title II"

with_runtime=$(jq -c '.runtime_minutes = 120' <<< "$update")
json_request PUT "/films/$id" 200 "$with_runtime"
check '.runtime_minutes == 120'
for invalid in 0 -1 1.5 '"120"' true; do
  bad=$(jq -c --argjson value "$invalid" '.runtime_minutes = $value' <<< "$update")
  json_request POST /films 400 "$bad"
  json_request PUT "/films/$id" 400 "$bad"
done
request GET "/films/$id" 200
check '.runtime_minutes == 120'

# A full replacement clears the runtime whether it is omitted or explicitly null.
json_request PUT "/films/$id" 200 "$update"
check 'has("runtime_minutes") and .runtime_minutes == null'
request GET "/films/$id" 200
check 'has("runtime_minutes") and .runtime_minutes == null'
json_request PUT "/films/$id" 200 "$with_runtime"
check '.runtime_minutes == 120'
json_request PUT "/films/$id" 200 "$(jq -c '.runtime_minutes = null' <<< "$update")"
check 'has("runtime_minutes") and .runtime_minutes == null'
request GET "/films/$id" 200
check 'has("runtime_minutes") and .runtime_minutes == null'

json_request PUT "/films/$id" 200 "$(jq -c '.description = null' <<< "$update")"
check 'has("description") and .description == null'

request DELETE "/films/$id" 204
deleted=$id
id=""
request GET "/films/$deleted" 404
json_request PUT "/films/$deleted" 404 "$update"
request DELETE "/films/$deleted" 404
request GET /films 200
check '.total == $initial' --argjson initial "$initial"
echo "All film tests passed."
