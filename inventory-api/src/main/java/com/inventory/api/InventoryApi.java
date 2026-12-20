package com.inventory.api;

import com.inventory.api.label.LabelStore;
import com.inventory.api.label.gateway.DisabledLabelStore;
import com.inventory.api.label.gateway.HttpLabelStore;
import com.inventory.common.auth.ServiceKey;
import com.inventory.common.config.Config;
import com.inventory.common.http.ApiServer;
import com.inventory.common.http.HealthModule;
import com.inventory.common.http.TokenAccessGuard;
import com.inventory.db.DataSources;
import com.inventory.db.Database;
import com.inventory.db.Migrator;
import com.inventory.identity.IdentityModule;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/** A running inventory service: connection pool, up-to-date schema and HTTP server. */
public final class InventoryApi implements AutoCloseable {

    private final HikariDataSource dataSource;
    private final ApiServer server;

    private InventoryApi(HikariDataSource dataSource, ApiServer server) {
        this.dataSource = dataSource;
        this.server = server;
    }

    public static InventoryApi start(Config config) throws IOException {
        // Loopback by default: connections are not encrypted.
        InetSocketAddress address = new InetSocketAddress(
                config.get("INVENTORY_BIND_ADDRESS", "127.0.0.1"),
                config.getInt("INVENTORY_PORT", 8080, 0, 65535));
        Duration sessionLifetime = Duration.ofDays(config.getInt("AUTH_SESSION_DAYS", 30, 1, 365));
        HikariDataSource dataSource = DataSources.pooled(config, "INVENTORY", "inventory");
        boolean started = false;
        try {
            Migrator migrator = new Migrator(dataSource);
            // Accounts first: boxes and items refer to groups.
            migrator.migrate(IdentityModule.MIGRATIONS);
            migrator.migrate(InventoryModule.MIGRATIONS);
            Database database = new Database(dataSource);
            // The local time zone decides what "today" is; the JDBC driver gives the database
            // session the same zone. PostgreSQL stores microseconds, so tick at that precision.
            Clock clock = Clock.tick(Clock.systemDefaultZone(), Duration.ofNanos(1_000));
            IdentityModule identity = new IdentityModule(database, clock, sessionLifetime);
            ApiServer server = new ApiServer(
                    address,
                    List.of(
                            new HealthModule(database::isReachable),
                            identity,
                            new InventoryModule(database, clock, labelStore(config))),
                    new TokenAccessGuard(identity.authenticator()));
            server.start();
            started = true;
            return new InventoryApi(dataSource, server);
        } finally {
            if (!started) {
                dataSource.close();
            }
        }
    }

    private static LabelStore labelStore(Config config) {
        String url = config.get("SCANNER_GATEWAY_URL", "http://127.0.0.1:8081");
        return url.equalsIgnoreCase("off")
                ? new DisabledLabelStore()
                : new HttpLabelStore(url, ServiceKey.load(config));
    }

    public int port() {
        return server.port();
    }

    @Override
    public void close() {
        server.close();
        dataSource.close();
    }
}
