import http.ApiServer;
import infrastructure.DatabaseSchema;
import infrastructure.JsonConfig;
import infrastructure.SQLite;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;

public class Main {
    public static void main(String[] args) throws SQLException, IOException {

        // Set database path to the first argument if it exists or to a default value
        Path databasePath = args.length > 0
                ? Path.of(args[0])
                : Path.of("data/marquee.db");

        // Create parent folder if it doesn't exist yet
        Path parent = databasePath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        // Connect to the database
        SQLite database = new SQLite(databasePath);
        try (Connection connection = database.getConnection()) {
            // Initialize database schema
            DatabaseSchema.initialize(connection);
        }

        JsonMapper mapper = JsonConfig.create();

        ApiServer server = new ApiServer(8080, mapper);

        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));

        server.start();
    }
}
