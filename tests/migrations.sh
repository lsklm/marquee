#!/usr/bin/env bash
# Run with bash tests/migrations.sh. No running server or existing database needed.
set -euo pipefail
cd "$(dirname "$0")/.."

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
db="$tmp/catalogue.db"
resources=src/main/resources

sql() {
    sqlite3 -bail "$db" "$@"
}

expect() {
    local actual
    actual=$(sql "$1")
    if [[ "$actual" != "$2" ]]; then
        echo "FAIL: $1 — expected '$2', got '$actual'" >&2
        exit 1
    fi
}

# Compare all original columns, including nullable descriptions and generated timestamps.
snapshot() {
    sql -quote 'SELECT film_id, title, year, description, created_at FROM films ORDER BY film_id;
                SELECT * FROM genres ORDER BY genre_id;
                SELECT * FROM film_genres ORDER BY film_id, genre_id;
                SELECT * FROM screenings ORDER BY screening_id;'
}

migrate() {
    mvn -q compile exec:exec -Dexec.executable=java \
        "-Dexec.args=-cp %classpath tests/Migrate.java \"$db\""
}

# Reproduce an unversioned Marquee catalogue before the runtime column existed.
for file in 01_films 02_genres 03_film-genres 04_screenings; do
    sql ".read $resources/migrations/$file.sql"
done
sql ".read $resources/seed.sql"
expect "SELECT count(*) FROM pragma_table_info('films') WHERE name='runtime_minutes'" 0
expect 'SELECT (SELECT count(*) FROM films), (SELECT count(*) FROM genres),
               (SELECT count(*) FROM film_genres), (SELECT count(*) FROM screenings)' '25|10|47|30'
snapshot > "$tmp/before"
echo "PASS: Baseline contains 25 films, 10 genres, 47 links and 30 screenings"

migrate
expect 'SELECT version FROM schema_migrations WHERE version <= 5 ORDER BY version' $'1\n2\n3\n4\n5'
snapshot > "$tmp/after"
diff -u "$tmp/before" "$tmp/after"
expect 'PRAGMA foreign_key_check' ''
expect 'SELECT count(*) FROM films WHERE runtime_minutes IS NULL' 25
echo "PASS: Migration 005 preserved every original record and relationship"

sql 'UPDATE films SET runtime_minutes = 120 WHERE film_id = 1'
expect 'SELECT runtime_minutes FROM films WHERE film_id = 1' 120
for value in 0 -1 1.5 "'abc'"; do
    if sql "UPDATE films SET runtime_minutes = $value WHERE film_id = 1" 2>"$tmp/error"; then
        echo "FAIL: Accepted runtime $value" >&2
        exit 1
    fi
    grep -qi 'CHECK constraint failed' "$tmp/error" || { cat "$tmp/error" >&2; exit 1; }
done
echo "PASS: Runtime accepts positive integers and rejects invalid values"

sql .dump > "$tmp/first-run"
migrate
sql .dump > "$tmp/second-run"
diff -u "$tmp/first-run" "$tmp/second-run"
echo "PASS: Running migrations again left data, schema and history unchanged"
