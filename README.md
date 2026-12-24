# Marquee

Marquee is a shared film catalogue built with Java 21, Maven and SQLite. The application currently initializes the database and exits.

## Progress

- [x] Set up Git and Maven and ignore build output and local SQLite files.
- [x] Merge the first feature branch through a pull request.
- [x] Create the database and missing tables on startup and preserve records across restarts.
- [x] Enable foreign keys on every SQLite connection.
- [x] Create the four catalogue tables and document their constraints.
- [x] Verify that deleting a film removes its screenings and genre links, and deleting a genre preserves films.
- [x] Add seed data and loading instructions.
- [ ] Implement the HTTP API and its validation rules.
- [ ] Add a rerunnable API test collection and complete the documentation.

See [TODO.md](TODO.md) for the full checklist.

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

Pass `data/marquee-test.db` as the first argument to `Main` to use the seeded catalogue.

### Verify the test data

```sh
sqlite3 -header -column data/marquee-test.db "
SELECT (SELECT COUNT(*) FROM films) AS films,
       (SELECT COUNT(*) FROM genres) AS genres,
       (SELECT COUNT(*) FROM film_genres) AS film_genres,
       (SELECT COUNT(*) FROM screenings) AS screenings;"
```

Expect 25 films, 10 genres, 47 film-genre links and 30 screenings. With 20 items per page, the second unfiltered page should contain 5 films or 10 screenings. Filtering screenings by the UTC date `2025-10-03` should return 4 results.
