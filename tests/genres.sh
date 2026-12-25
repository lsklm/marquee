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
name="Test Genre ${tmp##*/}"
id=""

cleanup() {
  if [[ -n "$id" ]]; then
    # SQLite can reuse IDs. Only remove the record if its name still matches.
    if curl -fsS --max-time 10 "$BASE_URL/genres" |
        jq -e --arg name "$name" --argjson id "$id" 'any(.[]; .genre_id == $id and .name == $name)' >/dev/null; then
      curl -fsS --max-time 10 -X DELETE "$BASE_URL/genres/$id" >/dev/null ||
        echo "Could not clean up $name" >&2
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
  request POST /genres "$1" -H 'Content-Type: application/json' --data "$2"
}

request GET /genres 200
jq -e 'type == "array"' "$body" >/dev/null || fail "expected an array"

post 201 "$(jq -nc --arg name "  $name  " '{name: $name}')"
id=$(jq -er --arg name "$name" '
  select(.name == $name) | .genre_id | select(type == "number" and . > 0 and . == floor)
' "$body") || fail "expected a generated ID and trimmed name"

post 409 "$(jq -nc --arg name "$name" '{name: ($name | ascii_downcase)}')"
request GET /genres 200
jq -e --arg name "$name" --argjson id "$id" '
  [.[] | select(.name == $name)] == [{genre_id: $id, name: $name}]
' "$body" >/dev/null || fail "expected the created genre exactly once"

request GET "/genres/$id" 405
grep -Eqi '^Allow: *DELETE[[:space:]]*$' "$headers" || fail "expected Allow: DELETE"
request DELETE "/genres/$id" 204
deleted_id=$id
id=""
request DELETE "/genres/$deleted_id" 404

for payload in '{}' '{"name":"   "}' '{"name":42}' 'null' '{'; do
  post 400 "$payload"
  jq -e '.error.details | type == "array" and length > 0' "$body" >/dev/null ||
    fail "expected validation details"
done

request DELETE /genres 405
request DELETE /genres/abc 404
request DELETE /genres/0 400
request DELETE /genres/999999999999 400
request DELETE "/genres/$deleted_id/" 404

request GET /genres 200
jq -e --arg name "$name" 'all(.[]; .name != $name)' "$body" >/dev/null ||
  fail "deleted genre still listed"
echo "All genre tests passed."
