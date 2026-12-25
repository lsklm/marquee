package repository;

import infrastructure.SQLite;
import model.Genre;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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
                genres.add(new Genre(rs.getInt("genre_id"), rs.getString("name")));
            }

            return genres;
        }
    }
}