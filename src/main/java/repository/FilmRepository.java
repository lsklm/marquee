package repository;

import infrastructure.SQLite;
import model.Film;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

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
                films.add(new Film(
                        rs.getInt("film_id"),
                        rs.getString("title"),
                        rs.getInt("year"),
                        rs.getString("description"),
                        rs.getString("created_at")
                        ));
            }

            return films;
        }
    }
}