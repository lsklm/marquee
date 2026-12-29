# ADR 001 — HTTP integration tests with Bash, curl and jq

Accepted on 2026-12-29

## Context

Marquee already has five scripts that send HTTP requests and check responses. Running them by hand requires selecting a database, starting the server and choosing the right test mode. A previous run reached a catalogue without the expected seed data. We need a repeatable command that exercises the real server locally and in CI.

## Decision

Keep Bash as the test runner, curl as the HTTP client and jq for JSON assertions. Use [tests/run-all.sh](../../tests/run-all.sh) as the entry point from the repository root.

```sh
bash tests/run-all.sh
```

The runner starts Marquee through Maven with a temporary database path. It checks the startup message and polls the health endpoint before sending requests. Marquee initializes the schema, so the first phase exercises normal startup. The runner checks all three empty collections and runs film and screening tests before loading the seed data with sqlite3. It then runs all five suites, enabling seeded assertions for films and screenings.

## Alternatives considered

- **JUnit 5 with Java HttpClient** would integrate with Maven test reporting and allow typed helpers. Moving the existing assertions into Java would duplicate work while the scripts already cover the HTTP contract.
- **JUnit 5 with REST Assured** would simplify some HTTP assertions. It would also add a dependency and require replacing the current request helpers.

## Consequences

Reviewers and CI can use the same command. A failed check produces a nonzero exit status, and an exit trap stops the background process and removes the temporary directory. Individual scripts remain useful for debugging.

The environment must provide Bash, curl, jq and sqlite3 alongside Java and Maven. Port 8080 must be free, so simultaneous runs need separate environments. The readiness check depends on the startup message. If logging changes that message, update the runner in the same change.
