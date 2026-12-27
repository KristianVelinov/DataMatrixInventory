package com.inventory.system;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.logging.Logger;

/**
 * The PostgreSQL database the database-backed tests run against. The tests <b>erase its data</b>,
 * so its name must end in {@code _test}. The defaults match {@code database/create-databases.sql}.
 */
final class TestDatabase {

    static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/inventory_test";
    private static final String DEFAULT_LOGIN = "inventory";
    private static final int CONNECT_TIMEOUT_SECONDS = 3;
    private static final Logger LOG = Logger.getLogger(TestDatabase.class.getName());

    private TestDatabase() {
    }

    static String url() {
        String url = setting("INVENTORY_TEST_DB_URL", DEFAULT_URL);
        if (!url.split("\\?", 2)[0].endsWith("_test")) {
            throw new IllegalStateException("Refusing to wipe a database whose name does not end in _test");
        }
        return url;
    }

    static String user() {
        return setting("INVENTORY_TEST_DB_USER", DEFAULT_LOGIN);
    }

    static String password() {
        return setting("INVENTORY_TEST_DB_PASSWORD", DEFAULT_LOGIN);
    }

    static Connection connect() throws SQLException {
        DriverManager.setLoginTimeout(CONNECT_TIMEOUT_SECONDS);
        return DriverManager.getConnection(url(), user(), password());
    }

    /** Whether the database can be reached; tests that need it are skipped, not failed, if not. */
    static boolean isReachable() {
        url(); // a wrongly named database is a mistake to report, not a reason to skip
        return Probe.REACHABLE;
    }

    private static String setting(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    /** Tries once per test run. */
    private static final class Probe {

        static final boolean REACHABLE = tryToConnect();

        private static boolean tryToConnect() {
            try (Connection ignored = connect()) {
                return true;
            } catch (SQLException e) {
                LOG.warning("Database tests are SKIPPED: " + url() + " is not reachable (" + e.getMessage()
                        + "). Start PostgreSQL and run database/create-databases.sql, see the README.");
                return false;
            }
        }
    }
}
