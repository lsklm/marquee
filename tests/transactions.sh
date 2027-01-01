#!/usr/bin/env bash
# bash tests/transactions.sh starts a temporary server using the full suite's setup.
set -euo pipefail

if [[ $# -eq 0 ]]; then
  cd "$(dirname "$0")/.."
  exec bash tests/run-all.sh --transactions
fi

# Internal invocation by run-all.sh. The parent owns the database and cleanup.
db=$1
[[ -f "$db" ]] || { echo "Missing test database" >&2; exit 1; }
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
body="$tmp/body"

sql() {
  sqlite3 -bail "$db" "$@"
}

fail() {
  echo "FAIL: $*" >&2
  if [[ -s "$body" ]]; then cat "$body" >&2; echo >&2; fi
  exit 1
}

check() {
  local expression=$1
  shift
  jq -e "$@" "$expression" "$body" >/dev/null || fail "$method $path — $expression"
}

request() {
  method=$1
  path=$2
  local expected=$3 actual
  shift 3
  actual=$(curl -sS --max-time 10 -X "$method" -o "$body" -w '%{http_code}' \
    "$@" "$BASE_URL$path")
  [[ "$actual" == "$expected" ]] || fail "$method $path expected $expected, got $actual"
  if [[ "$expected" == 204 ]]; then
    [[ ! -s "$body" ]] || fail "expected an empty response"
  elif [[ "$expected" == 500 ]]; then
    check '. == {error:{code:500,message:"Internal server error"}}'
  elif (( expected >= 400 )); then
    check '.error.code == $code and (.error.message | type == "string" and length > 0)' --argjson code "$expected"
  fi
}

post() {
  request POST "$1" "$2" -H 'Content-Type: application/json' --data "$3"
}

unchanged() {
  sql .dump > "$tmp/after"
  diff -u "$tmp/$1" "$tmp/after" || fail "database changed after $2"
}

# FAIL preserves earlier writes in the statement, including cascades. The service
# must roll back the transaction to restore them. Use only our own fixture IDs.
reject_delete() {
  local table=$1 key=$2 id=$3
  sql .dump > "$tmp/before"
  sql "CREATE TRIGGER reject_delete AFTER DELETE ON $table
       WHEN OLD.$key = $id BEGIN SELECT RAISE(FAIL, 'forced deletion failure'); END;"
  request DELETE "/$table/$id" 500
  sql 'DROP TRIGGER reject_delete'
  unchanged before "failed $table deletion"
  request GET "/films/$film" 200
  check '(.genres | length) == 2'
  request GET "/screenings/$screening" 200
  check '.film_id == $film' --argjson film "$film"
  echo "PASS: Failed $table deletion restored all rows and links"
}

[[ "$(sql 'SELECT (SELECT count(*) FROM films) + (SELECT count(*) FROM genres)')" == 0 ]] ||
  fail "expected an empty disposable catalogue"
sql .dump > "$tmp/empty"

post /genres 201 '{"name":"Drama"}'
first=$(jq -er '.genre_id | select(type == "number" and . > 0)' "$body")
post /genres 201 '{"name":"Comedy"}'
second=$(jq -er '.genre_id | select(type == "number" and . > 0)' "$body")
sql .dump > "$tmp/genres"

# The first association succeeds before the second fails.
for code in 404 409; do
  bad=$first
  if [[ "$code" == 404 ]]; then bad=$((second + 1)); fi
  post /films "$code" "{\"title\":\"Rollback\",\"year\":2024,\"genre_ids\":[$first,$bad]}"
  unchanged genres "POST /films returning $code"
  request GET /films 200
  check '.total == 0 and .films == []'
  echo "PASS: HTTP $code left no partial film or genre link"
done

for ids in '[0]' '[-1]' '[null]' '["Drama"]'; do
  post /films 400 "{\"title\":\"Invalid\",\"year\":2024,\"genre_ids\":$ids}"
done
unchanged genres "invalid genre IDs"

for ids in null '[]'; do
  post /films 201 "{\"title\":\"No genres\",\"year\":2024,\"genre_ids\":$ids}"
  check '.genres == []'
  request DELETE "/films/$(jq -er .film_id "$body")" 204
done

post /films 201 "{\"title\":\"Double bill\",\"year\":2024,\"genre_ids\":[$first,$second]}"
film=$(jq -er '.film_id | select(type == "number" and . > 0)' "$body")
check '[.genres[].genre_id] | sort == [$a,$b]' --argjson a "$first" --argjson b "$second"
post /screenings 201 "{\"film_id\":$film,\"venue\":\"Hall A\",\"screening_time\":\"2028-01-01T12:00:00Z\"}"
screening=$(jq -er '.screening_id' "$body")
echo "PASS: Created a film with both genres and a screening"

reject_delete films film_id "$film"
reject_delete genres genre_id "$first"

request DELETE "/genres/$first" 204
request GET "/films/$film" 200
check '[.genres[].genre_id] == [$id]' --argjson id "$second"
request GET "/screenings/$screening" 200
request DELETE "/films/$film" 204
request GET "/screenings/$screening" 404
[[ "$(sql 'SELECT count(*) FROM film_genres')" == 0 ]] || fail "film links survived deletion"
request DELETE "/genres/$second" 204
unchanged empty "cleanup"
echo "All transaction tests passed."
