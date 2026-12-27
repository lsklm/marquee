package repository;

import infrastructure.SQLite;
import model.Screening;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ScreeningRepository {
    private final SQLite database;

    public ScreeningRepository(SQLite database) {
        this.database = database;
    }

    public List<Screening> findAll() throws SQLException {
        String sql = """
                SELECT s.screening_id, s.film_id, f.title AS film_title, s.venue, s.screening_time
                FROM screenings s
                JOIN films f ON f.film_id = s.film_id
                ORDER BY s.screening_time, s.screening_id
                """;

        List<Screening> screenings = new ArrayList<>();

        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            while (rs.next()) {
                screenings.add(mapRow(rs));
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

    private Screening mapRow(ResultSet rs) throws SQLException {
        return new Screening(
                rs.getInt("screening_id"),
                rs.getInt("film_id"),
                rs.getString("film_title"),
                rs.getString("venue"),
                rs.getString("screening_time")
        );
    }
}