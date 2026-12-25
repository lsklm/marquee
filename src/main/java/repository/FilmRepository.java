package repository;

import infrastructure.SQLite;
import model.Film;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FilmRepository {
    private final SQLite database;

    public FilmRepository(SQLite database) {
        this.database = database;
    }

    public List<Film> findAll() throws SQLException {
        String sql = """
                SELECT film_id, title, year, description, created_at
                FROM films
                ORDER BY year DESC, film_id
                """;
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            List<Film> films = new ArrayList<>();

            while (rs.next()) {
                films.add(mapRow(rs));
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

    private Film mapRow(ResultSet rs) throws SQLException {
        return new Film(
                rs.getInt("film_id"),
                rs.getString("title"),
                rs.getInt("year"),
                rs.getString("description"),
                rs.getString("created_at")
        );
    }
}