#!/usr/bin/env bash

BASE_URL="${BASE_URL:-http://localhost:8080}"
FAILED=0

test_request() {
  local method=$1
  local path=$2
  local expected=$3

  local actual
  actual=$(curl -sS -o /dev/null -w "%{http_code}" -X "$method" "$BASE_URL$path")

  if [[ "$actual" == "$expected" ]]; then
    echo "PASS: $method $path → $actual"
  else
    echo "FAIL: $method $path → expected $expected, got $actual"
    ((FAILED++))
  fi
}

test_request GET /health 200
test_request POST /health 405
test_request DELETE /health 405
test_request GET /unknown 404
test_request GET /healthcheck 404
test_request GET /health/ 404
test_request POST /unknown 404

echo
echo "Failed tests: $FAILED"

if [[ "$FAILED" -gt 0 ]]; then
  exit 1
fi

exit 0