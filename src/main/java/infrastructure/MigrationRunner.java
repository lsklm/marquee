package infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MigrationRunner {

    private record Migration(
            int version,
            String filename
    ) {}

    private static final List<Migration> MIGRATIONS = List.of(
            new Migration(1, "01_films.sql"),
            new Migration(2, "02_genres.sql"),
            new Migration(3, "03_film-genres.sql"),
            new Migration(4, "04_screenings.sql"),
            new Migration(5, "05_film-runtime.sql")
    );

    public static void migrate(Connection connection) throws SQLException, IOException {
        if (!connection.getAutoCommit()) {
            throw new SQLException("Migration runner requires auto-commit enabled");
        }

        createMigrationsTable(connection);

        Set<Integer> appliedVersions = getAppliedVersions(connection);

        for (Migration migration : MIGRATIONS) {
            if (!appliedVersions.contains(migration.version())) {
                applyMigration(connection, migration);
            }
        }
    }

    private static Set<Integer> getAppliedVersions(Connection connection) throws SQLException {
        String sql = """
                SELECT version FROM schema_migrations
                """;

        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            Set<Integer> appliedVersions = new HashSet<>();

            while (rs.next()) {
                appliedVersions.add(rs.getInt("version"));
            }

            return appliedVersions;
        }
    }

    private static String readMigration(Migration migration) throws IOException {
        try (InputStream input = MigrationRunner.class.getResourceAsStream("/migrations/" + migration.filename())) {

            if (input != null) {
                return new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
            throw new IOException(migration.filename() + " not found");
        }
    }

    private static void applyMigration(Connection connection, Migration migration) throws SQLException, IOException {
        String sql = readMigration(migration);

        connection.setAutoCommit(false);

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
            recordMigration(connection, migration);
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private static void recordMigration(Connection connection, Migration migration) throws SQLException {
        String sql = """
                INSERT INTO schema_migrations (version, filename)
                VALUES (?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, migration.version());
            statement.setString(2, migration.filename());

            statement.executeUpdate();
        }
    }

    private static void createMigrationsTable(Connection connection) throws SQLException {
        String sql = """
                CREATE TABLE IF NOT EXISTS schema_migrations (
                    version INTEGER PRIMARY KEY,
                    filename TEXT NOT NULL UNIQUE,
                    applied_at TEXT NOT NULL DEFAULT (
                        strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
                    )
                )
                """;

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }
}