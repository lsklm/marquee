package infrastructure;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseSchema {
    public static void initialize(Connection connection) {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                        CREATE TABLE IF NOT EXISTS films (
                            film_id INTEGER PRIMARY KEY,
                            title TEXT NOT NULL CHECK (length(trim(title)) > 0),
                            year INTEGER NOT NULL CHECK (typeof(year) = 'integer' AND year > 0),
                            description TEXT,
                            created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')));
                        """);

            statement.execute("""
                        CREATE TABLE IF NOT EXISTS genres (
                            genre_id INTEGER PRIMARY KEY,
                            name TEXT NOT NULL COLLATE NOCASE UNIQUE CHECK (length(trim(name)) > 0));
                        """);

            statement.execute("""
                        CREATE TABLE IF NOT EXISTS film_genres (
                            film_id INTEGER NOT NULL REFERENCES films (film_id) ON DELETE CASCADE,
                            genre_id INTEGER NOT NULL REFERENCES genres (genre_id) ON DELETE CASCADE,
                            PRIMARY KEY (film_id, genre_id));
                        """);

            statement.execute("""
                        CREATE TABLE IF NOT EXISTS screenings (
                            screening_id INTEGER PRIMARY KEY,
                            film_id INTEGER NOT NULL REFERENCES films (film_id) ON DELETE CASCADE,
                            venue TEXT NOT NULL CHECK (length(trim(venue)) > 0),
                            screening_time TEXT NOT NULL CHECK (length(trim(screening_time)) > 0));
                        """);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
}
