package repository;

import exception.ConflictException;
import exception.NotFoundException;
import infrastructure.SQLite;
import org.sqlite.SQLiteException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class FilmGenreRepository {
    private final SQLite database;

    public FilmGenreRepository(SQLite database) {
        this.database = database;
    }

    public void assign(int filmId, int genreId) throws SQLException {
        try (Connection connection = database.getConnection()) {
            assign(connection, filmId, genreId);
        }
    }

    public void assign(Connection connection, int filmId, int genreId) throws SQLException {
        String sql = """
                INSERT INTO film_genres (film_id, genre_id)
                VALUES (?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, filmId);
            statement.setInt(2, genreId);
            statement.executeUpdate();

        } catch (SQLiteException e) {
            switch (e.getResultCode()) {
                case SQLITE_CONSTRAINT_PRIMARYKEY ->
                    throw new ConflictException("Genre already assigned");
                case SQLITE_CONSTRAINT_FOREIGNKEY ->
                    throw new NotFoundException("Film or genre not found");

                default -> throw e;
            }
        }
    }

    public boolean remove(int filmId, int genreId) throws SQLException {
        String sql = """
                DELETE FROM film_genres
                WHERE film_id = ? AND genre_id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, filmId);
            statement.setInt(2, genreId);
            return statement.executeUpdate() > 0;
        }
    }
}