# ADR 003 — Version SQLite changes with a Java migration runner

Accepted on 2026-12-30

## Context

The original startup code created missing tables. Once a table existed, repeating its creation statement could not add a column. Festival organizers need film runtimes for scheduling, and existing catalogues already contain films, genre links and screenings that must survive the upgrade.

## Decision

Use a small [Java runner](../../src/main/java/infrastructure/MigrationRunner.java) with an ordered list of [SQL resources](../../src/main/resources/migrations). An explicit list makes the execution order visible and works when resources are packaged in a JAR. The server runs pending versions before accepting requests.

The runner creates `schema_migrations` and reads the recorded versions. Each pending file and its history row share a transaction. If recording a version fails, the schema change rolls back too. Earlier successful versions remain committed.

Versions 01–04 create the original catalogue tables with `IF NOT EXISTS`. This lets an unversioned database with the original Marquee schema adopt the same history as a new database. Version 05 adds `films.runtime_minutes`. A positive integer expresses the duration in minutes. A null value means the duration is unknown, so existing films need no invented default.

## Alternatives considered

- Maintaining a single startup script would leave us without a record of which changes each database has received.
- A library such as Flyway could handle migration discovery and checksum validation. For five SQLite migrations we chose to keep the transaction and history logic visible and avoid another dependency.

## Consequences

Append a new numbered file and register it in ascending order in `MIGRATIONS`. The runner skips recorded versions and does not check file contents. Editing an applied file can leave environments with different schemas.

The baseline assumes existing tables match Marquee. It cannot detect incompatible tables with the same names. Back up existing databases before upgrading and inspect customized schemas separately. Keep sample data out of startup migrations.

Run `bash tests/migrations.sh` to check an upgrade with existing data, the runtime constraint and a second run.
