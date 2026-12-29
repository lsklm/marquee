# ADR 002 — Continuous integration with GitHub Actions

Accepted on 2026-12-29

## Context

Final Cut requires the full test suite to run on every push and failing tests to block merges. The school Gitea repository does not offer Actions. Marquee also has a GitHub repository, and [ADR 001](001-test-framework.md) established a single command for running the HTTP tests.

## Decision

Use GitHub Actions for continuous integration. Push development branches to GitHub and open pull requests there so the repository that runs the checks can also enforce them.

The Java CI workflow in `.github/workflows/integration-tests.yml` runs the `build-and-test` job on pushes and pull requests. It uses an Ubuntu runner with Temurin 21, caches Maven dependencies, installs sqlite3, curl and jq, and runs `bash tests/run-all.sh`. Using the same command locally and in CI keeps test setup in one place.

Configure an active GitHub ruleset for `main` that requires a pull request, a passing `build-and-test` check and an up-to-date branch. Leave the bypass list empty. A solo developer can merge a passing change without requiring another reviewer.

## Alternatives considered

- **Gitea Actions** would keep checks and pull requests on the school repository, but Actions is unavailable there.
- **External CI connected to Gitea** could keep reviews on Gitea. It would require a separate runner or service and a way to report and enforce check results on the school server.
- **Local tests alone** give fast feedback but can be skipped and cannot enforce a merge requirement.

## Consequences

GitHub provides a check result for each tested revision. The workflow and the merge rule are configured separately. The workflow reports failures, and the active ruleset blocks merging.

GitHub checks do not run on pushes made only to Gitea. GitHub rules also cannot block Gitea merges. Keep the school repository synchronized with commits that passed review on GitHub. Changes merged independently on Gitea bypass this protection.

## Verification

Open a temporary GitHub pull request with one deliberately incorrect test expectation. Confirm that the job fails and GitHub blocks merging. Restore the expectation, push again and confirm that the check passes and the block clears.
