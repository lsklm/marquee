package repository;

import exception.ConflictException;
import infrastructure.SQLite;
import model.Genre;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

import java.sql.*;
import java.util.*;

public class GenreRepository {
    private final SQLite database;

    public GenreRepository(SQLite database) {
        this.database = database;
    }

    public List<Genre> findAll() throws SQLException {
        String sql = """
                SELECT genre_id, name
                FROM genres
                ORDER BY name
                """;

        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            List<Genre> genres = new ArrayList<>();

            while (rs.next()) {
                genres.add(mapRow(rs));
            }

            return genres;
        }
    }

    public List<Genre> findByFilmId(int filmId) throws SQLException {
        String sql = """
                SELECT g.genre_id, g.name
                FROM genres g
                JOIN film_genres fg ON g.genre_id = fg.genre_id
                WHERE fg.film_id = ?
                ORDER BY g.name
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, filmId);

            List<Genre> genres = new ArrayList<>();

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    genres.add(mapRow(rs));
                }
            }

            return genres;
        }
    }

    public Map<Integer, List<Genre>> findByFilmIds(List<Integer> filmIds) throws SQLException {
        if (filmIds.isEmpty()) {
            return Map.of();
        }

        String placeholders = String.join(", ", Collections.nCopies(filmIds.size(), "?"));
        
        String sql = """
                SELECT fg.film_id, g.genre_id, g.name
                FROM genres g
                JOIN film_genres fg ON g.genre_id = fg.genre_id
                WHERE fg.film_id IN (%s)
                ORDER BY fg.film_id, g.name
                """.formatted(placeholders);

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            for (int i = 0; i < filmIds.size(); i++) {
                statement.setInt(i + 1, filmIds.get(i));
            }

            Map<Integer, List<Genre>> genresByFilmId = new HashMap<>();

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    int filmId = rs.getInt("film_id");

                    genresByFilmId
                            .computeIfAbsent(filmId, key -> new ArrayList<>())
                            .add(mapRow(rs));
                }
            }

            return genresByFilmId;
        }
    }

    public Genre create(String name) throws SQLException {
        String sql = """
                INSERT INTO genres (name)
                VALUES (?)
                RETURNING genre_id, name
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, name);

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Unable to create genre");
                }
                return mapRow(rs);
            } catch (SQLiteException e) {
                if (e.getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE) {
                    throw new ConflictException("Genre already exists");
                }

                throw e;
            }
        }
    }

    public boolean delete(int genreId) throws SQLException {
        try (Connection connection = database.getConnection()) {
            return delete(connection, genreId);
        }
    }

    public boolean delete(Connection connection, int genreId) throws SQLException {
        String sql = """
                DELETE FROM genres
                WHERE genre_id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, genreId);
            return statement.executeUpdate() > 0;
        }
    }

    private Genre mapRow(ResultSet rs) throws SQLException {
        return new Genre(rs.getInt("genre_id"), rs.getString("name"));
    }
}