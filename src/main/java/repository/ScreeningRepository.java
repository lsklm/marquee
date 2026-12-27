package repository;

import infrastructure.SQLite;
import model.Screening;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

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