# Marquee

Marquee is a shared film catalogue built with Java 21, Maven and SQLite. The HTTP API supports health checks, films, genres, film-genre associations and screenings.

## Quick start

Install JDK 21, Maven, Bash, curl, jq and the SQLite CLI (`sqlite3`). Run the commands from the repository root with port 8080 free.

### Run the full suite

```sh
bash tests/run-all.sh
```

This command runs the [migration test](#test-the-upgrade), compiles Marquee, starts the server with a temporary database, runs the [transaction tests](#test-transaction-rollback), checks the empty catalogue, loads the seed data and runs the six remaining HTTP suites. It stops the server and removes the temporary files on exit. A successful run ends with `All integration tests passed.`

### Explore the seeded API

To keep a server running after the tests, build and start a separate review instance. Use a new database filename if `data/review.db` already exists.

```sh
mkdir -p data
mvn compile exec:exec -Dexec.executable=java -Dexec.args="-cp %classpath tests/Migrate.java data/review.db"
sqlite3 -bail data/review.db ".read src/main/resources/seed.sql"
mvn exec:java -Dexec.args=data/review.db
```

In another terminal, check the server and list the first two films.

```sh
curl -fsS http://localhost:8080/health | jq
curl -fsS 'http://localhost:8080/films?per_page=2' | jq
```

Expect `{"status":"ok"}` and a film page with `total` equal to 25. Press Ctrl+C in the server terminal before running the full suite again.

[Build and run](#build-and-run) · [API routes](#api-routes) · [HTTP tests](#run-the-http-tests) · [Seed data](#load-the-test-catalogue) · [Design decisions](docs/design.md) · [Testing ADR](docs/adr/001-test-framework.md) · [ER diagram](docs/catalogue.svg) · [Project checklist](TODO.md)

## Build and run

Install JDK 21 and Maven. Maven downloads SQLite JDBC and Jackson Databind using the versions in [pom.xml](pom.xml). The optional seed and verification commands below also require the SQLite CLI.

From the project root, compile and run the application with the default database:

```sh
mvn compile exec:java
```

Before the server listens for requests, it applies [pending migrations](#upgrade-an-existing-catalogue) in order, one transaction per migration. It does not load test data automatically.

The server listens on port 8080 on all network interfaces. Leave it running while testing and press Ctrl+C to stop it. Stop the current instance before starting another with a different database.

The API has no authentication. Use a trusted network because anyone who can reach the server can change the catalogue.

## API routes

Use `http://localhost:8080` as the base URL. Send JSON bodies with `Content-Type: application/json`. The linked sections include curl examples and error responses.

| Resource | Path | Methods and success codes |
| --- | --- | --- |
| [Health](#check-the-server) | `/health` | GET 200 |
| [Genres](#genres) | `/genres` | GET 200, POST 201 |
| [Genre](#delete-a-genre) | `/genres/{id}` | DELETE 204 |
| [Films](#films) | `/films` | GET 200, POST 201 |
| [Film](#create-and-retrieve-a-film) | `/films/{id}` | GET 200, PUT 200, DELETE 204 |
| [Assign genre](#assign-a-genre) | `/films/{id}/genres` | POST 201 |
| [Remove genre](#remove-a-genre-from-a-film) | `/films/{id}/genres/{genre_id}` | DELETE 204 |
| [Screenings](#screenings) | `/screenings` | GET 200, POST 201 |
| [Screening](#create-and-retrieve-a-screening) | `/screenings/{id}` | GET 200, PUT 200, DELETE 204 |

## Check the server

In a second terminal, run:

```sh
curl -i http://localhost:8080/health
```

Expect HTTP 200 with `Content-Type: application/json` and the body below. This checks that the server responds. It does not query SQLite.

```json
{"status":"ok"}
```

The router checks the exact path before the method, so an unknown path returns 404 even for a POST request.

| Request | Expected response |
| --- | --- |
| `GET /health` | 200 OK |
| `POST /health`, `DELETE /health` | 405 Method Not Allowed with `Allow: GET` |
| `GET /health/`, `GET /healthcheck`, `GET /unknown`, `POST /unknown` | 404 Not Found |

Errors use a shared JSON structure. For example, `POST /health` returns:

```json
{"error":{"code":405,"message":"Method not allowed"}}
```

The error code matches the HTTP status. Validation errors can include a nonempty `details` array. If an unexpected exception occurs before headers are sent, the router returns 500 with the message `Internal server error` and logs the exception on the server.

## Genres

### Create a genre

```sh
curl -i -X POST http://localhost:8080/genres \
  -H 'Content-Type: application/json' \
  -d '{"name":"Adventure"}'
```

A successful request returns **201 Created** with a generated ID. For example, on an empty database:

```json
{"genre_id":1,"name":"Adventure"}
```

The service trims surrounding whitespace. Missing, blank or non-string names and malformed JSON return **400**. Duplicate names return **409**, including ASCII case variants such as `adventure` and `Adventure`.

### List genres

```sh
curl -i http://localhost:8080/genres
```

**200 OK** returns all genres ordered by name. An empty catalogue returns `[]`. After the example above, the list contains one item:

```json
[{"genre_id":1,"name":"Adventure"}]
```

### Delete a genre

Replace `1` with the ID returned when you created your test genre. Deletion also removes that genre's links to films and preserves the films.

```sh
curl -i -X DELETE http://localhost:8080/genres/1
```

Success returns **204 No Content** with an empty body. Repeating the request returns **404** if the ID is still absent:

```json
{"error":{"code":404,"message":"Genre not found"}}
```

The ID path segment must contain only digits. Zero and values above 2147483647 return **400** on deletion. Nonnumeric segments and trailing slashes return **404**. Unsupported methods return **405** with `Allow: GET, POST` on `/genres` or `Allow: DELETE` on `/genres/{id}`.

## Films

### List and filter films

`GET /films` returns **200 OK**. The server applies all supplied filters together, then sorts by year descending and film ID ascending. Each film appears once with all its genres, even when filtering by one genre. List entries include `runtime_minutes` and omit the description. An unknown runtime appears as `null`.

| Parameter | Meaning | Default |
| --- | --- | --- |
| `title` | Literal substring, ignoring ASCII case | Any title |
| `year` | Exact positive integer | Any year |
| `genre` | Exact genre name, ignoring ASCII case | Any genre |
| `page` | Page number starting at 1 | 1 |
| `per_page` | Number of films per page, from 1 to 100 | 20 |

```sh
curl -sS 'http://localhost:8080/films?page=2&per_page=5'
curl -sS 'http://localhost:8080/films?genre=Horror&year=1982&title=Thing'
```

The second query matches one film in the [seed catalogue](#load-the-test-catalogue). Timestamps vary with the seed import time.

```json
{
  "page": 1,
  "per_page": 20,
  "total": 1,
  "films": [
    {
      "film_id": 11,
      "title": "The Thing",
      "year": 1982,
      "runtime_minutes": null,
      "created_at": "2025-09-15T10:30:00Z",
      "genres": [{"genre_id": 4, "name": "Horror"}, {"genre_id": 3, "name": "Science Fiction"}]
    }
  ]
}
```

`total` counts all matches before pagination. No matches give `total: 0` and `films: []`. A page beyond the last result also returns an empty array and keeps the full matching total.

### Create and retrieve a film

`POST /films` requires a nonblank string title and a positive integer year. The optional fields are `description`, `runtime_minutes` and [`genre_ids`](#create-a-film-with-genres). Supply the runtime as a positive integer in minutes, omit it or send `null` if unknown. The server ignores client-supplied `film_id` and `created_at`. These examples use Bash and jq to capture the generated ID for subsequent requests.

```sh
film=$(curl -fsS http://localhost:8080/films \
  -H 'Content-Type: application/json' \
  -d '{"title":"Test Screening","year":2024,"runtime_minutes":90}')
film_id=$(jq -er '.film_id' <<< "$film")
curl -i "http://localhost:8080/films/$film_id"
```

Creation returns **201 Created**. The subsequent `GET /films/{id}` returns **200 OK** with the same full record, for example:

```json
{"film_id":26,"title":"Test Screening","year":2024,"description":null,"runtime_minutes":90,"created_at":"2025-09-15T10:30:00Z","genres":[]}
```

### Update and delete a film

`PUT /films/{id}` requires `title`, `year` and `description`. Send `"description": null` to clear the description. Omitting the description returns **400**.

**Omitting `runtime_minutes` on PUT clears the saved runtime.** Sending `null` has the same effect. To keep the current duration, include it in the request. This example changes the runtime from 90 to 95 minutes.

```sh
curl -i -X PUT "http://localhost:8080/films/$film_id" \
  -H 'Content-Type: application/json' \
  -d '{"title":"Test Screening","year":2025,"description":"Revised cut","runtime_minutes":95}'
```

The **200 OK** response preserves the ID and creation time:

```json
{"film_id":26,"title":"Test Screening","year":2025,"description":"Revised cut","runtime_minutes":95,"created_at":"2025-09-15T10:30:00Z","genres":[]}
```

`DELETE /films/{id}` returns **204 No Content** with an empty body. It removes the film, its screenings and its genre links. The genres remain available to other films.

```sh
curl -i -X DELETE "http://localhost:8080/films/$film_id"
```

### Create a film with genres

Pass `genre_ids` to `POST /films` to assign existing genres during creation. Omitting the field, sending `null` or sending `[]` creates a film without genres. Each ID must be a positive integer.

On the [seed catalogue](#load-the-test-catalogue), this request assigns Action and Comedy.

```sh
curl -i http://localhost:8080/films \
  -H 'Content-Type: application/json' \
  -d '{"title":"Double Bill","year":2024,"genre_ids":[2,5]}'
```

The **201 Created** response includes the assigned genres. The ID and creation time will vary.

```json
{
  "film_id": 26,
  "title": "Double Bill",
  "year": 2024,
  "description": null,
  "runtime_minutes": null,
  "created_at": "2025-09-15T10:30:00Z",
  "genres": [{"genre_id": 2, "name": "Action"}, {"genre_id": 5, "name": "Comedy"}]
}
```

The film and its genre links are saved together. If any assignment fails, the server rolls back the entire creation. For example, `[2,2]` returns **409** and leaves no new film or link. To change genres later, use the [association endpoints](#film-genre-associations). Updating a film with PUT preserves its genre links.

### Film errors

For both POST and PUT, invalid runtimes such as `0`, `-1`, `1.5`, `"120"` and `true` return **400**. A rejected update leaves the saved film unchanged.

| Status | When it occurs |
| --- | --- |
| 400 | Malformed JSON, missing required fields, invalid field types, null or nonpositive entries in `genre_ids`, zero or negative runtime, invalid numeric query values or an ID outside the positive Java integer range on a numeric route |
| 404 | Unknown film ID, missing genre referenced by `genre_ids` or unmatched path, including a nonnumeric ID |
| 405 | Unsupported method. The Allow header lists GET and POST for `/films`, or GET, PUT and DELETE for `/films/{id}`. |
| 409 | Duplicate genre ID in a film creation request |

## Film-genre associations

A film can have several genres, and each genre can belong to many films. The API manages each link separately so you can change one assignment without replacing the others.

### Assign a genre

`POST /films/{id}/genres` links an existing genre to an existing film. On a fresh [seeded database](#load-the-test-catalogue), film 1 has Action and Comedy. This example adds Science Fiction (genre 3).

```sh
curl -i -X POST http://localhost:8080/films/1/genres \
  -H 'Content-Type: application/json' \
  -d '{"genre_id":3}'
```

**201 Created** returns the two IDs that identify the link.

```json
{"film_id":1,"genre_id":3}
```

Check the updated `genres` array in both the detail and list responses.

```sh
curl -sS http://localhost:8080/films/1 | jq '.genres'
curl -sS 'http://localhost:8080/films?title=Invisible' | jq '.films[] | select(.film_id == 1) | .genres'
```

### Remove a genre from a film

`DELETE /films/{id}/genres/{genre_id}` returns **204 No Content** with an empty body. Run this after the example above to restore the original assignments. The film, the genre and all other links remain intact.

```sh
curl -i -X DELETE http://localhost:8080/films/1/genres/3
```

| Status | When it occurs |
| --- | --- |
| 400 | Malformed JSON, missing or invalid `genre_id`, or a numeric path ID outside the positive Java integer range |
| 404 | Assignment references a missing film or genre, or the link to remove does not exist |
| 405 | Unsupported method. The Allow header lists POST for the collection or DELETE for an individual link. |
| 409 | The genre is already assigned to the film |

## Screenings

Each screening belongs to one film. Responses include the current `film_title`, so renaming a film updates what clients see for its screenings.

### List and filter screenings

`GET /screenings` returns **200 OK**. The server combines filters before counting and paging. Results are ordered by screening time, then screening ID for simultaneous screenings.

| Parameter | Meaning | Default |
| --- | --- | --- |
| `film_id` | Exact positive film ID | Any film |
| `venue` | Literal substring, ignoring ASCII case | Any venue |
| `date` | UTC calendar date in `YYYY-MM-DD` format, from midnight up to but excluding the next midnight | Any date |
| `page` | Page number starting at 1 | 1 |
| `per_page` | Number of screenings per page, from 1 to 100 | 20 |

On the [seeded database](#load-the-test-catalogue), this query matches one screening:

```sh
curl -sS 'http://localhost:8080/screenings?film_id=1&venue=Main%20Hall&date=2025-10-03'
```

```json
{
  "page": 1,
  "per_page": 20,
  "total": 1,
  "screenings": [
    {
      "screening_id": 1,
      "film_id": 1,
      "film_title": "The Invisible Fight",
      "venue": "Main Hall",
      "screening_time": "2025-10-03T19:30:00Z"
    }
  ]
}
```

An empty catalogue, no matches or a page beyond the results returns `screenings: []`. The `total` always counts all matches across pages.

### Create and retrieve a screening

`POST /screenings` requires an existing `film_id`, a nonblank `venue` and an ISO 8601 `screening_time` with a UTC offset or `Z`. The server trims the venue, converts the timestamp to UTC and discards fractional seconds. Both the `date` filter and the UTC timestamp must fall within years 0000 through 9999. For example, `9999-12-31T23:30:00-01:00` returns **400** because conversion to UTC moves it into year 10000.

The following examples use film 1 from the seed data and capture the new screening ID for later requests. Run them in the same Bash session.

```sh
screening=$(curl -fsS http://localhost:8080/screenings \
  -H 'Content-Type: application/json' \
  -d '{"film_id":1,"venue":"Studio B","screening_time":"2028-03-01T01:30:00.500+02:00"}')
screening_id=$(jq -er '.screening_id' <<< "$screening")
curl -i "http://localhost:8080/screenings/$screening_id"
```

Creation returns **201 Created**. The subsequent `GET /screenings/{id}` returns **200 OK** with the same record. In this example, the UTC date filter that finds the screening is `date=2028-02-29`.

```json
{"screening_id":31,"film_id":1,"film_title":"The Invisible Fight","venue":"Studio B","screening_time":"2028-02-29T23:30:00Z"}
```

### Update and delete a screening

`PUT /screenings/{id}` requires all three fields, even when only one changes. You can move a screening to another film by supplying its ID.

```sh
curl -i -X PUT "http://localhost:8080/screenings/$screening_id" \
  -H 'Content-Type: application/json' \
  -d '{"film_id":2,"venue":"Studio B","screening_time":"2028-03-01T17:00:00Z"}'
```

The **200 OK** response includes the new film title.

```json
{"screening_id":31,"film_id":2,"film_title":"2001: A Space Odyssey","venue":"Studio B","screening_time":"2028-03-01T17:00:00Z"}
```

`DELETE /screenings/{id}` removes only the screening and returns **204 No Content** with an empty body. The film and its other screenings remain intact.

```sh
curl -i -X DELETE "http://localhost:8080/screenings/$screening_id"
```

### Screening errors

| Status | When it occurs |
| --- | --- |
| 400 | Malformed JSON, missing or invalid fields, invalid dates or timestamps, or invalid numeric parameters |
| 404 | Unknown screening, missing film on creation or update, or unmatched path |
| 405 | Unsupported method. The Allow header lists GET and POST for `/screenings`, or GET, PUT and DELETE for `/screenings/{id}`. |

## Run the HTTP tests

For an isolated run, follow the [quick start](#quick-start). The [test runner](tests/run-all.sh) waits for the server to start and respond to `GET /health`. It exits with a nonzero status on failure. See [ADR 001](docs/adr/001-test-framework.md) for the tooling decision and trade-offs.

### Test transaction rollback

Stop any server using port 8080 and run this command from the project root.

```sh
bash tests/transactions.sh
```

The [transaction suite](tests/transactions.sh) starts its own server with an empty disposable database. It tries a valid genre followed by a missing or duplicate genre and checks that neither the film nor its first link survives. It also tests invalid IDs, creation without genres and successful creation with two genres.

To check deletions, the suite installs temporary test triggers that force an error after a film or genre is deleted. It expects a generic **500**, compares SQLite dumps to confirm rollback and checks that subsequent reads and deletes succeed. See [transaction boundaries](docs/design.md#transaction-boundaries) for the implementation.

### Run individual suites against a running server

Use a disposable catalogue because the scripts create, update and delete records. The scripts require Bash, curl and jq. **`--seeded` checks existing data. It does not import `seed.sql`.** The film and screening suites expect the original 25 films and 30 screenings.

Stop any server already using port 8080. [Create a fresh test database and start the server with it](#load-the-test-catalogue). In another terminal, confirm the running API reports the expected totals before running the suites from the project root.

```sh
curl -fsS http://localhost:8080/films | jq '.total'       # 25
curl -fsS http://localhost:8080/screenings | jq '.total'  # 30
```

If the totals differ, check that `-Dexec.args` points to the file you seeded. For a catalogue with your own data, omit `--seeded` from both commands to skip the seed-specific checks.

```sh
bash tests/health.sh
bash tests/genres.sh
bash tests/films.sh --seeded
bash tests/film-genres.sh
bash tests/screenings.sh --seeded
bash tests/sql-injection.sh
```

The [health script](tests/health.sh) checks the status, JSON body and Content-Type for all seven requests under [Check the server](#check-the-server). It also verifies `Allow: GET` on both 405 responses. It prints `Failed tests: 0` on success and exits with code 1 if any check fails.

The [genre script](tests/genres.sh) also requires `jq`. Use a [test database](#load-the-test-catalogue) with no concurrent writers. Seed data is optional.

```sh
bash tests/genres.sh
```

The script creates a temporary genre, captures its ID and deletes it. Its 18 requests check success and error responses, including duplicate names, invalid JSON, route matching and the empty deletion response. It exits on the first failure and attempts cleanup. A successful run prints `All genre tests passed.`

The [film script](tests/films.sh) requires Bash, curl and jq. Use a test database without concurrent writers. Choose one mode:

```sh
# Any starting catalogue, including an empty one
bash tests/films.sh

# Additional checks against the original seed data
bash tests/films.sh --seeded
```

Both modes create and delete temporary films. They verify runtime values in lists and details, reject invalid runtimes and check that omitted and explicit null values clear a saved runtime on PUT. They check validation errors, missing films, headers and pagination. The script stops on failure and attempts cleanup. Seeded mode also checks page boundaries, individual and combined filters, and nested genres. Run it on a fresh [seeded database](#load-the-test-catalogue) before changing any seed records.

The [film-genre script](tests/film-genres.sh) works with an empty or seeded test database. It creates a film and two genres, checks assignment, duplicate rejection and removal, then verifies that unrelated links survive. It also checks error responses and attempts cleanup on failure. Run it without concurrent writers.

```sh
bash tests/film-genres.sh
```

The [screening script](tests/screenings.sh) passed live testing on December 27, 2026. Choose one mode:

```sh
# Any starting catalogue, including an empty one
bash tests/screenings.sh

# Additional checks against the original seed data
bash tests/screenings.sh --seeded
```

The script creates a temporary film and two screenings. It checks validation, UTC date boundaries, filters, pagination, updates, deletion and cleanup when a film is deleted. Seeded mode also checks the original 30 screenings, including the order of simultaneous showings. Use a test database without concurrent writers.

### SQL injection regression tests

Run the [SQL injection suite](tests/sql-injection.sh) against a running server with an empty or seeded disposable catalogue. Avoid concurrent writes while it runs.

```sh
bash tests/sql-injection.sh
```

The script saves text containing apostrophes, SQL keywords and punctuation in a film, genre and screening. It checks that title, genre and venue filters match only the intended records. It also checks that invalid numeric and date values return **400**, a malformed film ID path returns **404**, and valid requests still succeed. The script removes its test records.

For a database integrity check, run `bash tests/run-all.sh`. The full runner compares SQLite dumps immediately before and after the regression suite and fails if the schema or stored data changed. See [how Marquee binds SQL parameters](docs/design.md#parameterized-queries).

### Test a different server

The six scripts below accept a `BASE_URL` override for a server already running at a different address.

```sh
BASE_URL=http://localhost:9090 bash tests/health.sh
BASE_URL=http://localhost:9090 bash tests/genres.sh
BASE_URL=http://localhost:9090 bash tests/films.sh
BASE_URL=http://localhost:9090 bash tests/film-genres.sh
BASE_URL=http://localhost:9090 bash tests/screenings.sh
BASE_URL=http://localhost:9090 bash tests/sql-injection.sh
```

## JSON handling

[JsonConfig](src/main/java/infrastructure/JsonConfig.java) configures Jackson 3.3.1 to map Java names like `filmId` to JSON keys like `film_id` in both directions. The mapper rejects type conversions that could hide input errors.

| JSON field | Expected Java type | Result |
| --- | --- | --- |
| `"title": "42"` | String | Accepted |
| `"title": 42` | String | Rejected |
| `"year": 2023` | Integer | Accepted |
| `"year": "2023"` | Integer | Rejected |
| `"year": 2023.5` | Integer | Rejected |

Film titles, descriptions, genre names and screening venues cannot contain the NUL character (`\u0000`). The API returns **400** if one appears anywhere in these fields. A film description can still be JSON `null`.

For genre creation, the handler parses the request, the service validates the name and the repository binds it to a prepared SQL statement. The router maps validation errors to HTTP 400.

## Database

![Marquee ER diagram showing tables, columns, keys, constraints and deletion rules](docs/catalogue.svg)

See the [relationship and design notes](docs/design.md#data-model) and [versioned SQL migrations](src/main/resources/migrations).

The default path is `data/marquee.db`. Pass a different path as the first command-line argument to use another file.

The nullable columns are `films.description` and `films.runtime_minutes`. SQLite generates integer primary keys for films, genres and screenings.

| Table | Columns and constraints |
| --- | --- |
| films | `film_id INTEGER` primary key, `title TEXT` nonblank, `year INTEGER` positive, `description TEXT` nullable, `created_at TEXT` defaults to the current UTC time, `runtime_minutes INTEGER` nullable and positive when set |
| genres | `genre_id INTEGER` primary key, `name TEXT` nonblank and unique with SQLite NOCASE collation |
| film_genres | `film_id INTEGER` and `genre_id INTEGER` reference films and genres and form the composite primary key. Both references cascade on delete. |
| screenings | `screening_id INTEGER` primary key, `film_id INTEGER` references films and cascades on delete, `venue TEXT` and `screening_time TEXT` must be nonblank |
| schema_migrations | `version INTEGER` primary key, `filename TEXT` unique, `applied_at TEXT` defaults to the current UTC time |

The database generates `created_at` in UTC, for example `2025-09-15T10:30:00Z`. The API validates screening times and stores them in the same UTC format.

### Upgrade an existing catalogue

Stop the server and back up your database before upgrading. For the default database, choose an unused backup filename and run these commands from the project root.

```sh
sqlite3 data/marquee.db ".backup data/marquee-before-upgrade.db"
mvn compile exec:java
```

On an original Marquee database, migrations 01–04 keep the existing tables and record their versions. Migration 05 adds `runtime_minutes` with `NULL` for existing films. The runner assumes existing table definitions match the original catalogue. If you customized those tables, check them against the baseline files before upgrading.

Inspect the migration history in another terminal.

```sh
sqlite3 -header -column data/marquee.db "SELECT version, filename, applied_at FROM schema_migrations ORDER BY version"
```

If a migration fails, startup stops. Earlier versions remain committed. Resolve the cause and restart to retry the pending version. See [ADR 003](docs/adr/003-schema-migrations.md) for the transaction and versioning decisions.

### Test the upgrade

```sh
bash tests/migrations.sh
```

The test creates a temporary database with versions 01–04 and loads the seed data **before** applying the runtime migration. It compares all original rows, checks foreign keys and runtime constraints, then runs the migration runner again and compares database dumps. No HTTP server is required.

### Load the test catalogue

Follow [Explore the seeded API](#explore-the-seeded-api) to initialize `data/review.db` with the [migration helper](tests/Migrate.java), load [seed data](src/main/resources/seed.sql) and start the server. The helper calls the same runner as server startup. Use a fresh file for each import because the seed uses fixed IDs. Never load the seed into an existing catalogue.

### Verify the test data

```sh
sqlite3 -header -column data/review.db "
SELECT (SELECT COUNT(*) FROM films) AS films,
       (SELECT COUNT(*) FROM genres) AS genres,
       (SELECT COUNT(*) FROM film_genres) AS film_genres,
       (SELECT COUNT(*) FROM screenings) AS screenings;"
```

Expect 25 films, 10 genres, 47 film-genre links and 30 screenings. With 20 items per page, the second unfiltered page contains 5 films or 10 screenings. Filtering screenings by the UTC date `2025-10-03` returns 4 results.
