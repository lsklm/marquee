import infrastructure.MigrationRunner;
import infrastructure.SQLite;

import java.nio.file.Path;

// Run the application's startup migrations without starting the HTTP server.
class Migrate {
    public static void main(String[] args) throws Exception {
        SQLite database = new SQLite(Path.of(args[0]));
        try (var connection = database.getConnection()) {
            MigrationRunner.migrate(connection);
        }
    }
}
