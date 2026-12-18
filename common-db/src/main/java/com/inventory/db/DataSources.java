package com.inventory.db;

import com.inventory.common.config.Config;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

/** Creates the pooled connection source of a service. */
public final class DataSources {

    private DataSources() {
    }

    /**
     * Reads {@code <prefix>_DB_URL}, {@code _DB_USER}, {@code _DB_PASSWORD} and
     * {@code _DB_POOL_SIZE}, so each service can have its own database credentials.
     */
    public static HikariDataSource pooled(Config config, String prefix, String defaultName) {
        HikariConfig hikari = new HikariConfig();
        hikari.setPoolName(defaultName + "-pool");
        hikari.setJdbcUrl(config.get(prefix + "_DB_URL", "jdbc:postgresql://localhost:5432/" + defaultName));
        hikari.setUsername(config.get(prefix + "_DB_USER", defaultName));
        hikari.setPassword(config.get(prefix + "_DB_PASSWORD", defaultName));
        hikari.setMaximumPoolSize(config.getInt(prefix + "_DB_POOL_SIZE", 10, 1, 100));
        return new HikariDataSource(hikari);
    }
}
