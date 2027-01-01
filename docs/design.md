# How Marquee works

[API reference](../README.md) · [Database diagram](catalogue.svg) · [SQL migrations](../src/main/resources/migrations)

Marquee gives curators one place to update the catalogue. A client sends an HTTP request to the server and receives a status code and, usually, JSON. Everyone using that server reads and writes the same SQLite file. Running separate local servers with separate database files creates independent catalogues.

## Follow a screening request

Suppose a curator schedules film 1 at Main Hall. The client sends `POST /screenings` with this body.

```json
{"film_id":1,"venue":"Main Hall","screening_time":"2025-10-03T22:30:00+03:00"}
```

[Main](../src/main/java/Main.java) connects the components through their constructors. The JDK HTTP server forwards requests from its root context to the [router](../src/main/java/http/Router.java), which matches the path before checking the method. An unknown path gets 404. A recognized path with an unsupported method gets 405 and an `Allow` header.

| Layer | What happens to this request | Why the responsibility belongs here |
| --- | --- | --- |
| [Handler](../src/main/java/handler/ScreeningHandler.java) | Reads the JSON into a request record and passes three fields to the service. | HTTP details stay at the boundary. The service can be called without an HTTP exchange. |
| [Service](../src/main/java/service/ScreeningService.java) | Checks the film ID and venue, trims the venue and converts the time to `2025-10-03T19:30:00Z`. | Creation and updates apply the same rules. Clients can supply different offsets for the same instant. |
| [Repository](../src/main/java/repository/ScreeningRepository.java) | Binds values to a prepared statement. SQLite inserts the row and returns its generated ID and the associated film title. | SQL and SQLite constraint handling stay in one place. The database enforces the relationship even if another request deletes the film. |

The handler sends **201 Created** with the saved screening. If the film does not exist, the repository translates the foreign key failure into `NotFoundException`. The router returns **404**. A missing or nonpositive `film_id` instead fails validation before the insert and returns **400**.

## Route and response choices

- **Collections and items.** Clients create records by posting to a collection because SQLite assigns the ID. An item URL identifies the record to read, replace or delete. PUT replaces the editable fields. Film updates still accept requests from clients that predate `runtime_minutes`. An omitted runtime becomes `null`, so clients must send the current value to preserve it.
- **Film-genre links.** The pair of IDs uniquely identifies an assignment. A client can remove one link with `DELETE /films/{id}/genres/{genre_id}` without reading and resubmitting the film's other genres.
- **Different views of a film.** Lists omit descriptions to keep pages small. Detail responses include them. Separate request records let the server ignore client-supplied IDs and creation timestamps. A film update must include the description key, and an explicit `null` clears it.
- **One error format.** Clients can use the same code to read every error. The HTTP status matches `error.code`, the message explains the failure and an optional `details` array identifies validation problems. A conflict such as a duplicate link returns 409. Unexpected failures are logged on the server. If headers have not been sent, the client receives a generic 500 response to keep internal details private.

## Data model

![Films and genres connect through film_genres. Each screening references one film. All three foreign keys cascade on deletion.](catalogue.svg)

Before accepting requests, [MigrationRunner](../src/main/java/infrastructure/MigrationRunner.java) applies each pending SQL file and records its version in `schema_migrations` in the same transaction. This history table has no foreign keys to the catalogue. [ADR 003](adr/003-schema-migrations.md) explains how existing databases adopt the baseline.

Film runtime is optional so that a curator can catalogue a film before learning its duration. Film summaries and full records both expose `runtime_minutes` so clients can plan a programme from one list request. SQLite stores a positive integer in minutes or `NULL` for an unknown runtime.

The [connection factory](../src/main/java/infrastructure/SQLite.java) enables foreign keys for every connection because SQLite applies that setting per connection.

| Relationship | Reason | Effect of deletion |
| --- | --- | --- |
| Films and genres, many to many | A film can have several genres, and the same genre can describe many films. The composite primary key prevents duplicate pairs. | Deleting a genre removes its links and preserves the films. Removing a link preserves both records. |
| Films and screenings, one to many | Each showing has one film, a venue and a time. Looking up the film title by ID keeps every showing current after a rename. | Deleting a film removes its screenings and genre links. Deleting a screening leaves the film intact. |

A film can exist before a genre or screening is assigned. A genre can exist before any film uses it. SQLite checks required text with `length(trim(value)) > 0` and checks that the stored year is a positive integer. The service validates calendar dates and timestamps. Screening times use whole UTC seconds so chronological order agrees with text order for the four-digit years used in the catalogue.

## Transaction boundaries

The service decides which writes must succeed together. [TransactionManager](../src/main/java/infrastructure/TransactionManager.java) opens one connection, disables auto-commit and passes the connection to a callback. Repositories close their statements and result sets while the manager owns the connection. The manager commits before returning the result. A SQL or application exception triggers a rollback and propagates to the router.

| Operation | Writes in one transaction |
| --- | --- |
| Create a film | Insert the film, then use its generated ID to insert each requested genre link. A duplicate link or missing genre rolls back all inserts. |
| Delete a film | Delete the film. SQLite cascades the deletion to screenings and genre links. |
| Delete a genre | Delete the genre. SQLite cascades the deletion to its links while keeping the films. |

The [transaction tests](../tests/transactions.sh) use SQLite’s `RAISE(FAIL)` in an `AFTER DELETE` trigger. This leaves earlier changes in the transaction for the application to roll back. The tests compare the database before and after each forced failure, including the dependent rows.

## Parameterized queries

Marquee already used JDBC parameters for catalogue requests. The Final Cut audit checked how each repository builds SQL, including queries whose shape changes with the request.

- Film and screening searches select predefined conditions and join them with `AND`. For example, the title condition is `instr(lower(title), lower(?)) > 0`. The repository binds the search text, limit and offset separately. An apostrophe in a film title remains part of the title.
- The genre lookup for a page of films generates one `?` per film in the `IN` clause and binds each ID. Listing all genres uses a fixed query with no request values.
- Repositories bind path IDs and request fields for inserts, updates and deletes, including both IDs in a film-genre link.

Keep request values out of the SQL string when adding filters. Preparing a statement after interpolating user text would let that text change the query. The [regression suite](../tests/sql-injection.sh) exercises literal matching and validation through HTTP.

## Filtering and pagination

Both list endpoints default to page 1 and 20 items per page. The 100-item limit bounds response size. The service calculates the offset with 64-bit arithmetic. Each repository builds the same filter conditions for the page and the count, then applies the limit and offset only to the page. A unique ID breaks ties in film years and screening times.

The film query uses `EXISTS` to decide whether a film matches the requested genre. A separate batch query retrieves **all** genres for the films on that page. This preserves the complete genre list and avoids one lookup per film. A nonempty page uses three queries including the count. The queries use separate connections, so concurrent writes can change the catalogue between reads.

Screening date filters use the UTC calendar day. For example, a local showing at `2028-03-01T01:30:00+02:00` belongs to `date=2028-02-29`. Use the [screening tests](../tests/screenings.sh) to check that boundary.
