# Marquee

Marquee is a shared film catalogue built with Java 21, Maven and SQLite. The server supports health checks and listing, creating and deleting genres. Film, screening and film-genre routes are still in development.

## Progress

- [x] Set up Git and Maven and ignore build output and local SQLite files.
- [x] Merge the first feature branch through a pull request.
- [x] Create the database and missing tables on startup and preserve records across restarts.
- [x] Enable foreign keys on every SQLite connection.
- [x] Create the four catalogue tables and document their constraints.
- [x] Verify that deleting a film removes its screenings and genre links, and deleting a genre preserves films.
- [x] Add seed data and loading instructions.
- [x] Configure Jackson for snake_case field names and strict input types.
- [x] Start the HTTP server and handle exact paths, allowed methods and JSON errors.
- [x] Add seven curl checks for the health endpoint and routing.
- [x] Implement genre listing, creation and deletion with validation and curl tests.
- [ ] Implement films, screenings and film-genre associations.
- [ ] Extend the tests and documentation to cover every endpoint.

See [TODO.md](TODO.md) for the full checklist.

## Build and run

Install JDK 21 and Maven. Maven downloads SQLite JDBC and Jackson Databind using the versions in [pom.xml](pom.xml). The optional seed and verification commands below also require the SQLite CLI.

From the project root, compile and run the application with the default database:

```sh
mvn compile exec:java
```

A successful run creates missing tables in one transaction and preserves existing records. It does not load test data automatically.

The server listens on port 8080 on all network interfaces. Leave it running while testing and press Ctrl+C to stop it. Stop the current instance before starting another with a different database.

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

## Run the HTTP tests

With Bash and curl installed, run [the health script](tests/health.sh) from the project root while the server is running:

```sh
bash tests/health.sh
```

The script checks the seven HTTP status codes above. It prints `Failed tests: 0` on success and exits with code 1 if any check fails. It does not check response bodies or headers yet.

The [genre script](tests/genres.sh) also requires `jq`. Use a [test database](#load-the-test-catalogue) with no concurrent writers. Seed data is optional.

```sh
bash tests/genres.sh
```

The script creates a temporary genre, captures its ID and deletes it. Its 18 requests check success and error responses, including duplicate names, invalid JSON, route matching and the empty deletion response. It exits on the first failure and attempts cleanup. A successful run prints `All genre tests passed.`

Both scripts accept a `BASE_URL` override for a server already running at a different address:

```sh
BASE_URL=http://localhost:9090 bash tests/health.sh
BASE_URL=http://localhost:9090 bash tests/genres.sh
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

For genre creation, the handler parses the request, the service validates the name and the repository binds it to a prepared SQL statement. The router maps validation errors to HTTP 400.

## Database

The default path is `data/marquee.db`. Pass a different path as the first command-line argument to use another file.

All columns are required except `films.description`. SQLite generates integer primary keys for films, genres and screenings.

| Table | Columns and constraints |
| --- | --- |
| films | `film_id INTEGER` primary key, `title TEXT` nonblank, `year INTEGER` positive, `description TEXT` nullable, `created_at TEXT` defaults to the current UTC time |
| genres | `genre_id INTEGER` primary key, `name TEXT` nonblank and unique with SQLite NOCASE collation |
| film_genres | `film_id INTEGER` and `genre_id INTEGER` reference films and genres and form the composite primary key. Both references cascade on delete. |
| screenings | `screening_id INTEGER` primary key, `film_id INTEGER` references films and cascades on delete, `venue TEXT` and `screening_time TEXT` must be nonblank |

The database generates `created_at` in UTC, for example `2025-09-15T10:30:00Z`. The API will validate screening times before storing them in the same format.

### Load the test catalogue

With the SQLite command-line tool (`sqlite3`) installed, run these commands from the project root. They create a separate test database and leave `data/marquee.db` untouched.

Use a **new filename** each time you want a fresh dataset. The [seed script](src/main/resources/seed.sql) uses fixed IDs, so loading it twice into the same database will cause a constraint error.

```sh
mkdir -p data
sqlite3 -bail data/marquee-test.db ".read src/main/resources/schema.sql" ".read src/main/resources/seed.sql"
```

Run the application against the seeded catalogue:

```sh
mvn compile exec:java -Dexec.args=data/marquee-test.db
```

### Verify the test data

```sh
sqlite3 -header -column data/marquee-test.db "
SELECT (SELECT COUNT(*) FROM films) AS films,
       (SELECT COUNT(*) FROM genres) AS genres,
       (SELECT COUNT(*) FROM film_genres) AS film_genres,
       (SELECT COUNT(*) FROM screenings) AS screenings;"
```

Expect 25 films, 10 genres, 47 film-genre links and 30 screenings. With 20 items per page, the second unfiltered page should contain 5 films or 10 screenings. Filtering screenings by the UTC date `2025-10-03` should return 4 results.
