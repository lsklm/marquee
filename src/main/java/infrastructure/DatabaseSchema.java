package infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseSchema {
    public static void initialize(Connection connection) throws IOException, SQLException {
        try (InputStream input = DatabaseSchema.class.getResourceAsStream("/schema.sql");
             Statement statement = connection.createStatement()) {

            if (input == null) {
                throw new IOException("schema.sql not found");
            }

            String sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            statement.executeUpdate(sql);
        }
    }
}
