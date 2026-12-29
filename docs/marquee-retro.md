# Marquee retrospective

## What worked

The five Bash suites made it possible to repeat checks for all routes. The final review also caught a connection cleanup issue and UTC timestamps outside SQLite’s supported range.

## What to improve

Running integration tests required developers to prepare the test database and start the server with the correct configuration manually. This made results depend on each developer’s local setup.

## Actions items

| Action | How to check it in Final Cut |
| --- | --- |
| Start the README with a quick start for reviewers. List prerequisites and commands to build, seed, run and test the API in order. Put the detailed guide afterwards. | From a fresh checkout, follow only the quick start and confirm the full test suite passes. |
| Automate test database setup, server startup and cleanup. | Run one command from a clean checkout twice. Both runs pass and leave the developer catalogue untouched. |
| Save regression tests for edge cases found during review. | Run tests for embedded NUL characters, UTC year boundaries and recovery after a database error in CI. |
| Verify the release candidate on the same commit being merged. | Check that the required CI result belongs to the latest PR revision and includes all five existing suites. |

## Final Cut follow-up

For each agreed action, record the outcome, evidence from a test or PR, and any remaining work. Add the date of the review.