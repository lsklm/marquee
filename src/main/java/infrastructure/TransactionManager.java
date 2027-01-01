package infrastructure;

import java.sql.Connection;
import java.sql.SQLException;

public class TransactionManager {
    private final SQLite database;

    public TransactionManager(SQLite database) {
        this.database = database;
    }

    public <T> T execute(TransactionCallback<T> callback) throws SQLException {
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);

            try {
                T result = callback.execute(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }
        }
    }
}