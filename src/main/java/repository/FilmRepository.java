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

    public int count(FilmFilter filter) throws SQLException {
        List<Object> params = new ArrayList<>();
        String where = buildWhereClause(filter, params);

        String sql = """
                SELECT COUNT(*) AS total
                FROM films
                %s
                """.formatted(where);

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            bindParameters(statement, params);

            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                return rs.getInt("total");
            }
        }
    }

    public List<Film> findAll(FilmFilter filter, int limit, long offset) throws SQLException {
        List<Object> params = new ArrayList<>();
        String where = buildWhereClause(filter, params);

        String sql = """
                SELECT film_id, title, year, description, created_at, runtime_minutes
                FROM films
                %s
                ORDER BY year DESC, film_id
                LIMIT ? OFFSET ?
                """.formatted(where);
        params.add(limit);
        params.add(offset);

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            bindParameters(statement, params);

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
                SELECT film_id, title, year, description, created_at, runtime_minutes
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

    public Film create(String title, int year, String description, Integer runtimeMinutes) throws SQLException {
        try (Connection connection = database.getConnection()) {
            return create(connection, title, year, description, runtimeMinutes);
        }
    }

    public Film create(Connection connection, String title, int year, String description, Integer runtimeMinutes) throws SQLException {
        String sql = """
                INSERT INTO films (title, year, description, runtime_minutes)
                VALUES (?, ?, ?, ?)
                RETURNING film_id, title, year, description, created_at, runtime_minutes
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, title);
            statement.setInt(2, year);
            statement.setString(3, description);
            statement.setObject(4, runtimeMinutes, Types.INTEGER);

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Unable to create film");
                }

                return mapRow(rs);
            }
        }
    }

    public Optional<Film> update(int filmId, String title, int year, String description, Integer runtimeMinutes) throws SQLException {
        String sql = """
                UPDATE films
                SET title = ?, year = ?, description = ?, runtime_minutes = ?
                WHERE film_id = ?
                RETURNING film_id, title, year, description, created_at, runtime_minutes
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, title);
            statement.setInt(2, year);
            statement.setString(3, description);
            statement.setObject(4, runtimeMinutes, Types.INTEGER);
            statement.setInt(5, filmId);

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }

                return Optional.of(mapRow(rs));
            }
        }
    }

    public boolean delete(int filmId) throws SQLException {
        try (Connection connection = database.getConnection()) {
            return delete(connection, filmId);
        }
    }

    public boolean delete(Connection connection, int filmId) throws SQLException {
        String sql = """
                DELETE FROM films
                WHERE film_id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, filmId);
            return statement.executeUpdate() > 0;
        }
    }

    private Film mapRow(ResultSet rs) throws SQLException {
        int runtime = rs.getInt("runtime_minutes");
        Integer runtimeMinutes = rs.wasNull() ? null : runtime;
        return new Film(
                rs.getInt("film_id"),
                rs.getString("title"),
                rs.getInt("year"),
                rs.getString("description"),
                rs.getString("created_at"),
                runtimeMinutes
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

    private void bindParameters(PreparedStatement statement, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            statement.setObject(i + 1, params.get(i));
        }
    }
}