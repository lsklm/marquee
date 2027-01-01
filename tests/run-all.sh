#!/usr/bin/env bash
set -euo pipefail

export BASE_URL="http://localhost:8080"

TMP_DIR=$(mktemp -d)
DB="$TMP_DIR/test.db"
SERVER_PID=""

cleanup() {
    if [[ -n "$SERVER_PID" ]]; then
        kill "$SERVER_PID" 2>/dev/null || true
        wait "$SERVER_PID" 2>/dev/null || true
    fi

    rm -rf "$TMP_DIR"
}

trap cleanup EXIT

if [[ ${1:-} != --transactions ]]; then
    bash tests/migrations.sh
fi

# Start server
mvn compile exec:java -Dexec.args="$DB" >"$TMP_DIR/server.log" 2>&1 &
SERVER_PID=$!

# Wait for server
ready=false

for ((i = 0; i < 60; i++)); do
    if ! kill -0 "$SERVER_PID" 2>/dev/null; then
        break
    fi

    if grep -q "Server listening on: 8080" "$TMP_DIR/server.log" &&
        curl -fsS --max-time 2 "$BASE_URL/health" >/dev/null 2>&1; then
        ready=true
        break
    fi

    sleep 1
done

if [[ "$ready" != true ]]; then
    echo "Server failed to start"
    cat "$TMP_DIR/server.log"
    exit 1
fi

# Only the disposable database owned by this runner gets failure triggers.
bash tests/transactions.sh "$DB"
if [[ ${1:-} == --transactions ]]; then
    exit 0
fi

# Phase 1: Empty database
echo "Testing empty database..."

curl -fsS "$BASE_URL/films" |
    jq -e '.total == 0 and .films == []' >/dev/null

curl -fsS "$BASE_URL/genres" |
    jq -e '. == []' >/dev/null

curl -fsS "$BASE_URL/screenings" |
    jq -e '.total == 0 and .screenings == []' >/dev/null

bash tests/films.sh
bash tests/screenings.sh

# Phase 2: Seeded database
echo "Loading seed data..."

sqlite3 -bail "$DB" ".read src/main/resources/seed.sql"

echo "Testing seeded database..."

bash tests/health.sh
bash tests/genres.sh
bash tests/films.sh --seeded
bash tests/film-genres.sh
bash tests/screenings.sh --seeded

# Verify that the SQL regression suite leaves every seeded row and table intact.
sqlite3 -bail "$DB" .dump > "$TMP_DIR/before.sql"
bash tests/sql-injection.sh
sqlite3 -bail "$DB" .dump > "$TMP_DIR/after.sql"
diff -q "$TMP_DIR/before.sql" "$TMP_DIR/after.sql"

echo "All integration tests passed."
