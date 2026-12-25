package repository;

import infrastructure.SQLite;
import model.Genre;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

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
            }
        }
    }

    public boolean delete(int genreId) throws SQLException {
        String sql = """
                DELETE FROM genres
                WHERE genre_id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, genreId);
            return statement.executeUpdate() > 0;
        }
    }

    private Genre mapRow(ResultSet rs) throws SQLException {
        return new Genre(rs.getInt("genre_id"), rs.getString("name"));
    }
}