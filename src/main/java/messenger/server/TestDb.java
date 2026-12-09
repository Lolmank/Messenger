package messenger.server;

import messenger.db.Database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Helpers for the integration tests: a Database for messenger_test
 * and a way to empty it before each test.
 */
public final class TestDb {
    // if the URL in ChatServer.main has extra parameters, copy them here too
    private static final String URL = "jdbc:mysql://localhost:3306/messenger_test";

    private TestDb() {
    }

    public static Database database() {
        return new Database(URL, readFile("db_user.txt"), readFile("db_password.txt"));
    }

    // empties the test database; the room 'general' stays. The order matters:
    // messages reference users and rooms, so they have to go first.
    public static void clean(Database db) throws SQLException {
        try (Connection conn = db.getConnection();
             Statement st = conn.createStatement()) {
            st.executeUpdate("DELETE FROM messages");
            st.executeUpdate("DELETE FROM users");
            st.executeUpdate("DELETE FROM rooms WHERE name <> 'general'");
        }
    }

    private static String readFile(String fileName) {
        try {
            return Files.readString(Path.of(fileName)).strip();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + fileName + " in "
                    + Path.of("").toAbsolutePath(), e);
        }
    }
}