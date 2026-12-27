#!/usr/bin/env bash
# Requires curl and jq. Works with an empty or seeded database.
set -eu

BASE_URL="${BASE_URL:-http://localhost:8080}"
BASE_URL=${BASE_URL%/}
for tool in curl jq; do
  command -v "$tool" >/dev/null || { echo "Missing dependency: $tool" >&2; exit 1; }
done

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
headers="$tmp/headers"
body="$tmp/body"
failed=0

test_request() {
  local method=$1 path=$2 expected=$3 expected_body=$4 actual reason

  if ! actual=$(curl -sS --max-time 10 -X "$method" -D "$headers" -o "$body" \
      -w '%{http_code}' "$BASE_URL$path"); then
    reason="request failed"
  elif [[ "$actual" != "$expected" ]]; then
    reason="expected $expected, got $actual"
  elif ! grep -Eiq '^Content-Type:[[:space:]]*application/json[[:space:]]*(;|$)' "$headers"; then
    reason="expected Content-Type: application/json"
  elif [[ "$expected" == 405 ]] && ! grep -Eiq '^Allow:[[:space:]]*GET[[:space:]]*$' "$headers"; then
    reason="expected Allow: GET"
  elif ! jq -se --argjson expected "$expected_body" '. == [$expected]' "$body" >/dev/null; then
    reason="expected $expected_body, got $(cat "$body")"
  else
    echo "PASS: $method $path → $actual"
    return
  fi

  echo "FAIL: $method $path — $reason" >&2
  failed=$((failed + 1))
}

not_allowed='{"error":{"code":405,"message":"Method not allowed"}}'
not_found='{"error":{"code":404,"message":"Route not found"}}'

test_request GET /health 200 '{"status":"ok"}'
test_request POST /health 405 "$not_allowed"
test_request DELETE /health 405 "$not_allowed"
test_request GET /unknown 404 "$not_found"
test_request GET /healthcheck 404 "$not_found"
test_request GET /health/ 404 "$not_found"
test_request POST /unknown 404 "$not_found"

echo
echo "Failed tests: $failed"
[[ "$failed" -eq 0 ]]
