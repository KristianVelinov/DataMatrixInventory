package com.inventory.documents;

import com.inventory.common.auth.Authenticator;
import com.inventory.common.auth.RemoteAuthenticator;
import com.inventory.common.client.ServiceClient;
import com.inventory.common.config.Config;
import com.inventory.common.http.ApiServer;
import com.inventory.common.http.HealthModule;
import com.inventory.common.http.TokenAccessGuard;
import com.inventory.db.DataSources;
import com.inventory.db.Database;
import com.inventory.db.Migrator;
import com.inventory.documents.inventory.HttpItemDirectory;
import com.inventory.documents.storage.FileSystemBlobStore;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/** A running document service: connection pool, schema, file storage and HTTP server. */
public final class DocumentApi implements AutoCloseable {

    private final HikariDataSource dataSource;
    private final ApiServer server;

    private DocumentApi(HikariDataSource dataSource, ApiServer server) {
        this.dataSource = dataSource;
        this.server = server;
    }

    public static DocumentApi start(Config config) throws IOException {
        // Loopback by default: connections are not encrypted.
        InetSocketAddress address = new InetSocketAddress(
                config.get("DOCUMENT_BIND_ADDRESS", "127.0.0.1"),
                config.getInt("DOCUMENT_PORT", 8082, 0, 65535));
        long maxFileBytes = config.getInt("DOCUMENT_MAX_FILE_MB", 200, 1, 2048) * 1024L * 1024L;
        FileSystemBlobStore blobs = new FileSystemBlobStore(
                Path.of(config.get("DOCUMENT_STORE_DIR", "data/documents")));
        String inventoryUrl = config.get("INVENTORY_API_URL", "http://127.0.0.1:8080");
        HttpItemDirectory items = new HttpItemDirectory(inventoryUrl);
        // Accounts live with the inventory service.
        Authenticator accounts = new RemoteAuthenticator(
                new ServiceClient("inventory service", inventoryUrl, Duration.ofSeconds(5)));
        // The same database as the inventory service by default, with separately configurable access.
        HikariDataSource dataSource = DataSources.pooled(config, "DOCUMENT", "inventory");
        boolean started = false;
        try {
            new Migrator(dataSource).migrate(DocumentModule.MIGRATIONS);
            Database database = new Database(dataSource);
            ApiServer server = new ApiServer(
                    address,
                    List.of(
                            new HealthModule(database::isReachable),
                            new DocumentModule(database, blobs, items, maxFileBytes)),
                    new TokenAccessGuard(accounts));
            // So that someone whose large upload is refused still receives the reason.
            server.drainRejectedUpTo(2 * maxFileBytes);
            server.start();
            started = true;
            return new DocumentApi(dataSource, server);
        } finally {
            if (!started) {
                dataSource.close();
            }
        }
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
