package frs.data.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class DatabaseManager {
    private static DatabaseManager instance;

    private final Connection connection;

    private DatabaseManager() {
        try {
            Path dbPath = resolveDbPath();
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
            }
            initSchema();
            requireCurrentSchema(dbPath);
        } catch (ClassNotFoundException | SQLException | IOException e) {
            throw new RuntimeException("Failed to initialize database", e);
        }
    }

    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager();
        }
        return instance;
    }

    public Connection getConnection() {
        return connection;
    }

    private Path resolveDbPath() {
        Path appDir = Paths.get(System.getProperty("user.home"), ".flight-reservation-system");
        appDir.toFile().mkdirs();
        return appDir.resolve("flightres.db");
    }

    private void initSchema() throws IOException, SQLException {
        try (InputStream in = DatabaseManager.class.getResourceAsStream("/schema.sql")) {
            if (in == null) {
                throw new IOException("schema.sql not found on classpath");
            }
            String sql = new String(in.readAllBytes());
            for (String statement : sql.split(";")) {
                String trimmed = statement.trim();
                if (!trimmed.isEmpty()) {
                    try (Statement st = connection.createStatement()) {
                        st.execute(trimmed);
                    }
                }
            }
        }
    }

    /**
     * {@code CREATE TABLE IF NOT EXISTS} silently keeps an old table shape in
     * place when the schema changes. This turns that into a clear error
     * instead of a confusing "no such column" failure the first time a new
     * query runs, by checking for a column the current schema requires.
     */
    private void requireCurrentSchema(Path dbPath) throws SQLException {
        try (Statement st = connection.createStatement();
             java.sql.ResultSet rs = st.executeQuery("PRAGMA table_info(aircraft)")) {
            boolean hasRowsColumn = false;
            while (rs.next()) {
                if ("rows".equalsIgnoreCase(rs.getString("name"))) {
                    hasRowsColumn = true;
                    break;
                }
            }
            if (!hasRowsColumn) {
                throw new RuntimeException("Database schema is out of date (missing aircraft.rows). " +
                        "Delete " + dbPath + " and relaunch to recreate it with the current schema.");
            }
        }
    }
}
