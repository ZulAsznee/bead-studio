package com.dishvets.beadstudio.persistence;

import com.dishvets.beadstudio.color.LabColor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Manages the embedded SQLite catalog database lifecycle, schema initialization,
 * initial seed loading, and precomputed CIELAB color coordinates.
 */
public final class DatabaseManager {

    private final String jdbcUrl;

    /**
     * Creates a database manager targeting the default catalog path under the user's home directory.
     */
    public DatabaseManager() {
        this(defaultDbPath());
    }

    /**
     * Creates a database manager targeting a specific SQLite file path.
     *
     * @param dbPath path to the SQLite database file
     */
    public DatabaseManager(Path dbPath) {
        try {
            if (dbPath.getParent() != null) {
                Files.createDirectories(dbPath.getParent());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create SQLite directory: " + dbPath.getParent(), e);
        }
        this.jdbcUrl = "jdbc:sqlite:" + dbPath.toAbsolutePath();
    }

    /**
     * Returns the default SQLite catalog file location ({@code ~/.beadstudio/catalog.db}).
     *
     * @return default database file path
     */
    public static Path defaultDbPath() {
        return Path.of(System.getProperty("user.home"), ".beadstudio", "catalog.db");
    }

    /**
     * Opens a new SQLite JDBC connection with foreign key constraints enabled.
     *
     * @return active JDBC connection
     * @throws SQLException if opening or configuring the connection fails
     */
    public Connection openConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON;");
        }
        return conn;
    }

    /**
     * Initializes tables if absent and seeds the reference bead catalogs on first run.
     */
    public void initialize() {
        try (Connection conn = openConnection()) {
            executeSqlScript(conn, "/db/schema.sql");

            boolean needsSeed;
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM manufacturers")) {
                needsSeed = rs.next() && rs.getInt(1) == 0;
            }

            if (needsSeed) {
                conn.setAutoCommit(false);
                try {
                    executeSqlScript(conn, "/db/seed.sql");
                    populatePrecomputedLabCoordinates(conn);
                    conn.commit();
                } catch (Exception e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
            }
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Failed to initialize SQLite bead catalog", e);
        }
    }

    private void populatePrecomputedLabCoordinates(Connection conn) throws SQLException {
        List<ArticleHex> rows = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, hex_color FROM bead_articles")) {
            while (rs.next()) {
                rows.add(new ArticleHex(rs.getInt("id"), rs.getString("hex_color")));
            }
        }

        String updateSql = "UPDATE bead_articles SET lab_l = ?, lab_a = ?, lab_b = ?, text_dark = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
            for (ArticleHex row : rows) {
                LabColor lab = LabColor.fromHex(row.hex());
                boolean darkText = LabColor.isTextDark(row.hex());
                ps.setDouble(1, lab.l());
                ps.setDouble(2, lab.a());
                ps.setDouble(3, lab.b());
                ps.setInt(4, darkText ? 1 : 0);
                ps.setInt(5, row.id());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void executeSqlScript(Connection conn, String resourcePath) throws IOException, SQLException {
        String sql = readResource(resourcePath);
        StringBuilder statement = new StringBuilder();
        try (Statement st = conn.createStatement()) {
            for (String line : sql.split("\r?\n")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }
                statement.append(line).append('\n');
                if (trimmed.endsWith(";")) {
                    st.execute(statement.toString());
                    statement.setLength(0);
                }
            }
            if (!statement.toString().isBlank()) {
                st.execute(statement.toString());
            }
        }
    }

    private String readResource(String path) throws IOException {
        try (InputStream is = DatabaseManager.class.getResourceAsStream(path)) {
            if (is == null) {
                throw new IOException("SQL resource not found: " + path);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append('\n');
                }
                return sb.toString();
            }
        }
    }

    private record ArticleHex(int id, String hex) {
    }
}
