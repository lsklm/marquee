#!/usr/bin/env bash
# Requires curl and jq. Run against a local test database with no concurrent writers.
set -eu

BASE_URL="${BASE_URL:-http://localhost:8080}"
BASE_URL=${BASE_URL%/}
for tool in curl jq; do
  command -v "$tool" >/dev/null || { echo "Missing dependency: $tool" >&2; exit 1; }
done

tmp=$(mktemp -d)
body="$tmp/body"
headers="$tmp/headers"
# Usage: bash tests/film-genres.sh (no seed data required)
tag="Association ${tmp##*/}"
film=""
genre=""
other=""

cleanup() {
  local resource
  for resource in "films/$film" "genres/$genre" "genres/$other"; do
    [[ "$resource" == */ ]] && continue
    curl -fsS --max-time 10 -X DELETE "$BASE_URL/$resource" >/dev/null ||
      echo "Check test record $resource ($tag) after cleanup failure" >&2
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
      jq -e --argjson code "$expected" '
        .error.code == $code and (.error.message | type == "string" and length > 0)
      ' "$body" >/dev/null || fail "invalid error envelope"
    fi
  fi
  echo "PASS: $method $path → $actual"
}

post() {
  request POST "$1" "$2" -H 'Content-Type: application/json' --data "$3"
}

check() {
  local expression=$1
  shift
  jq -e "$@" "$expression" "$body" >/dev/null || fail "$expression"
}

# Only use IDs returned by successful creates for this run.
post /films 201 "$(jq -nc --arg title "$tag" '{title:$title, year:2020}')"
check '.title == $title and .genres == [] and (.film_id | type == "number" and . > 0 and . == floor)' --arg title "$tag"
film=$(jq -r '.film_id' "$body")

create_genre() {
  post /genres 201 "$(jq -nc --arg name "$1" '{name:$name}')"
  check '.name == $name and (.genre_id | type == "number" and . > 0 and . == floor)' --arg name "$1"
}

create_genre "$tag A"
genre=$(jq -r '.genre_id' "$body")
create_genre "$tag B"
other=$(jq -r '.genre_id' "$body")
links="/films/$film/genres"
title=$(jq -nr --arg title "$tag" '$title | @uri')
payload=$(jq -nc --argjson id "$genre" '{genre_id:$id}')

# Check both representations, including preservation of the second link.
check_genres() {
  local expected=$1
  request GET "/films/$film" 200
  check '[.genres[].genre_id] == $ids' --argjson ids "$expected"
  request GET "/films?title=$title" 200
  check '.total == 1 and .films[0].film_id == $film and [.films[0].genres[].genre_id] == $ids' \
    --argjson film "$film" --argjson ids "$expected"
}

post "$links" 201 "$payload"
check '.film_id == $film and .genre_id == $genre' --argjson film "$film" --argjson genre "$genre"
post "$links" 409 "$payload"
post "$links" 201 "$(jq -nc --argjson id "$other" '{genre_id:$id}')"
check_genres "[$genre,$other]"

request GET "$links" 405
grep -Eqi '^Allow: *POST[[:space:]]*$' "$headers" || fail "expected Allow: POST"
request POST "$links/$genre" 405
grep -Eqi '^Allow: *DELETE[[:space:]]*$' "$headers" || fail "expected Allow: DELETE"
for invalid in '{}' '{"genre_id":null}' '{"genre_id":0}' '{"genre_id":-1}' \
    '{"genre_id":"1"}' '{"genre_id":1.5}' '{'; do
  post "$links" 400 "$invalid"
  check '.error.details | type == "array" and length > 0'
done
post /films/0/genres 400 "$payload"
request DELETE "$links/0" 400
request DELETE "$links/abc" 404

request DELETE "$links/$genre" 204
request DELETE "$links/$genre" 404
check_genres "[$other]"
request GET /genres 200
check 'any(.[]; .genre_id == $id and .name == $name)' --argjson id "$genre" --arg name "$tag A"

# Use known deleted IDs for missing-resource checks, without assuming seed IDs.
request DELETE "/genres/$genre" 204
genre=""
post "$links" 404 "$payload"
request DELETE "/films/$film" 204
film=""
post "$links" 404 "$(jq -nc --argjson id "$other" '{genre_id:$id}')"
request GET /genres 200
check 'any(.[]; .genre_id == $id and .name == $name)' --argjson id "$other" --arg name "$tag B"
request DELETE "/genres/$other" 204
other=""
echo "All film-genre tests passed."
