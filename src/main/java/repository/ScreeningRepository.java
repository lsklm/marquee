package repository;

import exception.NotFoundException;
import infrastructure.SQLite;
import model.Screening;
import model.ScreeningFilter;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ScreeningRepository {
    private final SQLite database;
    private static final String RETURNING_CLAUSE = """
            RETURNING screening_id,
                film_id,
                (SELECT title FROM films WHERE film_id = screenings.film_id) AS film_title,
                venue,
                screening_time
            """;

    public ScreeningRepository(SQLite database) {
        this.database = database;
    }

    public int count(ScreeningFilter filter) throws SQLException {
        List<Object> params = new ArrayList<>();
        String where = buildWhereClause(filter, params);

        String sql = """
                SELECT COUNT(*) AS total
                FROM screenings s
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

    public List<Screening> findAll(ScreeningFilter filter, int limit, long offset) throws SQLException {
        List<Object> params = new ArrayList<>();
        String where = buildWhereClause(filter, params);

        String sql = """
                SELECT s.screening_id, s.film_id, f.title AS film_title, s.venue, s.screening_time
                FROM screenings s
                JOIN films f ON f.film_id = s.film_id
                %s
                ORDER BY s.screening_time, s.screening_id
                LIMIT ? OFFSET ?
                """.formatted(where);
        params.add(limit);
        params.add(offset);

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            bindParameters(statement, params);

            List<Screening> screenings = new ArrayList<>();

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    screenings.add(mapRow(rs));
                }
            }

            return screenings;
        }
    }

    public Optional<Screening> findById(int screeningId) throws SQLException {
        String sql = """
                SELECT s.screening_id, s.film_id, f.title AS film_title, s.venue, s.screening_time
                FROM screenings s
                JOIN films f ON f.film_id = s.film_id
                WHERE s.screening_id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, screeningId);

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }

                return Optional.of(mapRow(rs));
            }
        }
    }

    public Screening create(int filmId, String venue, String screeningTime) throws SQLException {
        String sql = """
                INSERT INTO screenings (film_id, venue, screening_time)
                VALUES (?, ?, ?)
                """ + RETURNING_CLAUSE;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, filmId);
            statement.setString(2, venue);
            statement.setString(3, screeningTime);

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Unable to create screening");
                }

                return mapRow(rs);
            } catch (SQLiteException e) {
                throw translateException(e);
            }
        }
    }

    public Optional<Screening> update(int screeningId, int filmId, String venue, String screeningTime) throws SQLException {
        String sql = """
                UPDATE screenings
                SET film_id = ?, venue = ?, screening_time = ?
                WHERE screening_id = ?
                """ + RETURNING_CLAUSE;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, filmId);
            statement.setString(2, venue);
            statement.setString(3, screeningTime);
            statement.setInt(4, screeningId);

            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }

                return Optional.of(mapRow(rs));
            } catch (SQLiteException e) {
                throw translateException(e);
            }
        }
    }

    public boolean delete(int screeningId) throws SQLException {
        String sql = """
                DELETE FROM screenings
                WHERE screening_id = ?
                """;

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, screeningId);
            return statement.executeUpdate() > 0;
        }
    }

    private Screening mapRow(ResultSet rs) throws SQLException {
        return new Screening(
                rs.getInt("screening_id"),
                rs.getInt("film_id"),
                rs.getString("film_title"),
                rs.getString("venue"),
                rs.getString("screening_time")
        );
    }

    private SQLException translateException(SQLiteException e) {
        if (e.getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_FOREIGNKEY) {
            throw new NotFoundException("Film not found");
        }

        return e;
    }

    private String buildWhereClause(ScreeningFilter filter, List<Object> params) {
        List<String> conditions = new ArrayList<>();

        if (filter.filmId() != null) {
            conditions.add("s.film_id = ?");
            params.add(filter.filmId());
        }

        if (filter.venue() != null) {
            conditions.add("instr(lower(venue), lower(?)) > 0");
            params.add(filter.venue());
        }

        if (filter.date() != null) {
            conditions.add("date(s.screening_time) = ?");
            params.add(filter.date());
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