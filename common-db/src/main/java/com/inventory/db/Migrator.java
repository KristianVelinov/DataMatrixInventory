package com.inventory.db;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.System.Logger.Level;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.sql.DataSource;

/**
 * Applies pending SQL scripts in one transaction. Applied scripts are immutable: change the
 * schema by adding a new version.
 */
public final class Migrator {

    private static final System.Logger LOG = System.getLogger(Migrator.class.getName());
    private static final Pattern FILE_NAME = Pattern.compile("V(\\d+)__\\w+\\.sql");

    private record Script(int version, String name, String sql, String checksum) {
    }

    private final DataSource dataSource;

    public Migrator(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** Returns the number of scripts applied by this call. */
    public int migrate(Migrations migrations) {
        List<Script> scripts = load(migrations);
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            boolean committed = false;
            try {
                int applied = apply(connection, migrations.module(), scripts);
                connection.commit();
                committed = true;
                return applied;
            } finally {
                if (!committed) {
                    connection.rollback();
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Migration of module '" + migrations.module() + "' failed: " + e.getMessage(), e);
        }
    }

    private int apply(Connection connection, String module, List<Script> scripts) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            // Released at commit; stops two starting instances from migrating at once.
            statement.execute("SELECT pg_advisory_xact_lock(hashtext('schema_migrations'))");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS schema_migrations (
                        module     text        NOT NULL,
                        version    integer     NOT NULL,
                        name       text        NOT NULL,
                        checksum   text        NOT NULL,
                        applied_at timestamptz NOT NULL DEFAULT now(),
                        PRIMARY KEY (module, version)
                    )""");
        }
        Map<Integer, String> history = history(connection, module);
        int newest = history.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
        for (Integer version : history.keySet()) {
            if (scripts.stream().noneMatch(script -> script.version() == version)) {
                throw new IllegalStateException("The database has version " + version + " of module '"
                        + module + "', which this build does not know. Is the application outdated?");
            }
        }

        int applied = 0;
        for (Script script : scripts) {
            String recorded = history.get(script.version());
            if (recorded != null) {
                if (!recorded.equals(script.checksum())) {
                    throw new IllegalStateException(script.name()
                            + " was edited after it had been applied. Add a new version instead.");
                }
                continue;
            }
            if (script.version() < newest) {
                throw new IllegalStateException(script.name() + " is older than the applied version " + newest);
            }
            LOG.log(Level.INFO, "Applying {0}/{1}", module, script.name());
            try (Statement statement = connection.createStatement()) {
                statement.execute(script.sql());
            }
            record(connection, module, script);
            applied++;
        }
        return applied;
    }

    private static Map<Integer, String> history(Connection connection, String module) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT version, checksum FROM schema_migrations WHERE module = ? ORDER BY version")) {
            query.setString(1, module);
            try (ResultSet rows = query.executeQuery()) {
                Map<Integer, String> history = new LinkedHashMap<>();
                while (rows.next()) {
                    history.put(rows.getInt(1), rows.getString(2));
                }
                return history;
            }
        }
    }

    private static void record(Connection connection, String module, Script script) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO schema_migrations (module, version, name, checksum) VALUES (?, ?, ?, ?)")) {
            insert.setString(1, module);
            insert.setInt(2, script.version());
            insert.setString(3, script.name());
            insert.setString(4, script.checksum());
            insert.executeUpdate();
        }
    }

    private static List<Script> load(Migrations migrations) {
        List<Script> scripts = new ArrayList<>();
        int previous = 0;
        for (String name : migrations.scripts()) {
            Matcher matcher = FILE_NAME.matcher(name);
            if (!matcher.matches()) {
                throw new IllegalStateException("Bad migration file name: " + name);
            }
            int version = Integer.parseInt(matcher.group(1));
            if (version <= previous) {
                throw new IllegalStateException("Migration versions must be ascending: " + name);
            }
            previous = version;
            String sql = read(migrations.location() + "/" + name);
            scripts.add(new Script(version, name, sql, checksum(sql)));
        }
        return scripts;
    }

    private static String read(String resource) {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        try (InputStream in = loader.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Missing migration resource: " + resource);
            }
            // Same checksum whether Git checked the file out with LF or CRLF line endings.
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String checksum(String sql) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(sql.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
