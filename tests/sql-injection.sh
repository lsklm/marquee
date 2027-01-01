#!/usr/bin/env bash
# Run against a disposable Marquee instance with no concurrent writers.
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"
BASE_URL=${BASE_URL%/}
for tool in curl jq; do
  command -v "$tool" >/dev/null || { echo "Missing dependency: $tool" >&2; exit 1; }
done

tmp=$(mktemp -d)
body="$tmp/body"
film=""
genre=""

cleanup() {
  local resource
  # The film owns the test screening and association. Remove only IDs we created.
  for resource in "films/$film" "genres/$genre"; do
    [[ "$resource" == */ ]] && continue
    curl -fsS --max-time 10 -X DELETE "$BASE_URL/$resource" >/dev/null ||
      echo "Could not clean up $resource" >&2
  done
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
  actual=$(curl -sS --max-time 10 -X "$method" -o "$body" -w '%{http_code}' \
    "$@" "$BASE_URL$path")
  [[ "$actual" == "$expected" ]] || fail "expected $expected, got $actual"
  if [[ "$expected" == 204 ]]; then
    [[ ! -s "$body" ]] || fail "expected an empty response"
  elif (( expected >= 400 )); then
    check '.error.code == $code and (.error.message | type == "string" and length > 0)' --argjson code "$expected"
  fi
}

post() {
  request POST "$1" "$2" -H 'Content-Type: application/json' --data "$3"
}

# Use a unique marker so the same checks work with an empty or seeded catalogue.
literal="O'Brien; SELECT 'A&B' -- ${tmp##*/}"
encoded=$(jq -rn --arg value "$literal" '$value | @uri')
request GET "/films?title=$encoded" 200
check '.total == 0 and .films == []'
request GET "/screenings?venue=$encoded" 200
check '.total == 0 and .screenings == []'

post /films 201 "$(jq -nc --arg text "$literal" '{title:$text, year:2020, description:$text}')"
film=$(jq -er '.film_id | select(type == "number" and . > 0)' "$body")
check '.title == $text and .description == $text' --arg text "$literal"
post /genres 201 "$(jq -nc --arg text "$literal" '{name:$text}')"
genre=$(jq -er '.genre_id | select(type == "number" and . > 0)' "$body")
check '.name == $text' --arg text "$literal"
post "/films/$film/genres" 201 "$(jq -nc --argjson id "$genre" '{genre_id:$id}')"
post /screenings 201 "$(jq -nc --argjson film "$film" --arg text "$literal" \
  '{film_id:$film, venue:$text, screening_time:"2028-01-01T12:00:00Z"}')"
screening=$(jq -er '.screening_id | select(type == "number" and . > 0)' "$body")

for field in title genre; do
  request GET "/films?$field=$encoded" 200
  check '.total == 1 and [.films[].film_id] == [$id] and .films[0].title == $text' \
    --argjson id "$film" --arg text "$literal"
done
request GET "/screenings?venue=$encoded" 200
check '.total == 1 and [.screenings[].screening_id] == [$id] and
       .screenings[0].venue == $text and .screenings[0].film_title == $text' \
  --argjson id "$screening" --arg text "$literal"
echo "PASS: SQL-like text survives writes and matches only the intended records"

for path in "/films?year=2020$encoded" "/films?page=1$encoded" "/films?per_page=1$encoded" \
    "/screenings?film_id=$film$encoded" "/screenings?date=2028-01-01$encoded"; do
  request GET "$path" 400
done
request GET "/films/$film$encoded" 404
post "/films/$film/genres" 400 "$(jq -nc --arg text "$literal" '{genre_id:$text}')"
echo "PASS: Invalid numbers, dates and path IDs return client errors"

request GET "/films/$film" 200
check '.title == $text and .description == $text and .genres == [{genre_id:$id, name:$text}]' \
  --arg text "$literal" --argjson id "$genre"
request GET "/screenings/$screening" 200
check '.film_id == $film and .venue == $text' --argjson film "$film" --arg text "$literal"
request DELETE "/films/$film" 204
film=""
request DELETE "/genres/$genre" 204
genre=""
request GET "/screenings/$screening" 404
request GET "/films?title=$encoded" 200
check '.total == 0 and .films == []'
echo "PASS: Catalogue remains usable after rejected requests and cleanup"
