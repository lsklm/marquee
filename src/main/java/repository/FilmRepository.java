package repository;

import infrastructure.SQLite;
import model.Film;
import model.FilmFilter;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FilmRepository {
    private final SQLite database;

    public FilmRepository(SQLite database) {
        this.database = database;
    }

    public int count() throws SQLException {
        String sql = """
                SELECT COUNT(*) AS total
                FROM films
                """;

        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            rs.next();
            return rs.getInt("total");
        }
    }

    public List<Film> findAll(int limit, long offset) throws SQLException {
        String sql = """
                SELECT film_id, title, year, description, created_at
                FROM films
                ORDER BY year DESC, film_id
                LIMIT ? OFFSET ?
                """;
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, limit);
            statement.setLong(2, offset);

            List<Film> films = new ArrayList<>();

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    films.add(mapRow(rs));
                }
            }

            return films;
        }
    }

    public Optional<Film> findById(int filmId) throws SQLException {
        String sql = """
                SELECT film_id, title, year, description, created_at
                FROM films
                WHERE film_id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, filmId);

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }

                return Optional.of(mapRow(rs));
            }
        }
    }

    public Film create(String title, int year, String description) throws SQLException {
        String sql = """
                INSERT INTO films (title, year, description)
                VALUES (?, ?, ?)
                RETURNING film_id, title, year, description, created_at
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, title);
            statement.setInt(2, year);
            statement.setString(3, description);

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Unable to create film");
                }

                return mapRow(rs);
            }
        }
    }

    public Optional<Film> update(int filmId, String title, int year, String description) throws SQLException {
        String sql = """
                UPDATE films
                SET title = ?, year = ?, description = ?
                WHERE film_id = ?
                RETURNING film_id, title, year, description, created_at
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, title);
            statement.setInt(2, year);
            statement.setString(3, description);
            statement.setInt(4, filmId);

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }

                return Optional.of(mapRow(rs));
            }
        }
    }

    public boolean delete(int filmId) throws SQLException {
        String sql = """
                DELETE FROM films
                WHERE film_id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, filmId);
            return statement.executeUpdate() > 0;
        }
    }

    private Film mapRow(ResultSet rs) throws SQLException {
        return new Film(
                rs.getInt("film_id"),
                rs.getString("title"),
                rs.getInt("year"),
                rs.getString("description"),
                rs.getString("created_at")
        );
    }

    private String buildWhereClause(FilmFilter filter, List<Object> params) {
        List<String> conditions = new ArrayList<>();

        if (filter.title() != null) {
            conditions.add("instr(lower(title), lower(?)) > 0");
            params.add(filter.title());
        }

        if (filter.year() != null) {
            conditions.add("year = ?");
            params.add(filter.year());
        }

        if (filter.genre() != null) {
            conditions.add("""
                    EXISTS (
                        SELECT 1
                        FROM film_genres fg
                        JOIN genres g ON g.genre_id = fg.genre_id
                        WHERE fg.film_id = films.film_id
                            AND g.name = ?
                    )
                    """);
            params.add(filter.genre());
        }

        if (conditions.isEmpty()) {
            return "";
        }

        return "WHERE " + String.join(" AND ", conditions);
    }

    private void bindParamater(PreparedStatement statement, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            statement.setObject(i + 1, params.get(i));
        }
    }
}