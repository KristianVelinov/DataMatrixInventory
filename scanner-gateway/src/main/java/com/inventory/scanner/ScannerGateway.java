package com.inventory.scanner;

import com.inventory.common.auth.RemoteAuthenticator;
import com.inventory.common.auth.ServiceKey;
import com.inventory.common.client.ServiceClient;
import com.inventory.common.config.Config;
import com.inventory.common.http.ApiServer;
import com.inventory.common.http.HealthModule;
import com.inventory.common.http.TokenAccessGuard;
import com.inventory.scanner.datamatrix.DataMatrixDecoder;
import com.inventory.scanner.datamatrix.DataMatrixEncoder;
import com.inventory.scanner.http.InternalStickerController;
import com.inventory.scanner.http.LabelController;
import com.inventory.scanner.http.ScanController;
import com.inventory.scanner.http.StickerController;
import com.inventory.scanner.label.LabelService;
import com.inventory.scanner.label.PdfLabelRenderer;
import com.inventory.scanner.label.PngLabelRenderer;
import com.inventory.scanner.label.SvgLabelRenderer;
import com.inventory.scanner.scan.EmulatedScanner;
import com.inventory.scanner.scan.HttpInventoryLookup;
import com.inventory.scanner.scan.ScanService;
import com.inventory.scanner.sticker.FileStickerStore;
import com.inventory.scanner.sticker.GroupStickers;
import com.inventory.scanner.sticker.StickerService;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * A running scanner gateway, and its composition root. It holds no inventory logic and has no
 * database access.
 */
public final class ScannerGateway implements AutoCloseable {

    private final ApiServer server;

    private ScannerGateway(ApiServer server) {
        this.server = server;
    }

    public static ScannerGateway start(Config config) throws IOException {
        FileStickerStore store = new FileStickerStore(
                Path.of(config.get("SCANNER_STICKER_FILE", "data/stickers.txt")));
        ServiceClient inventory = new ServiceClient("inventory API",
                config.get("INVENTORY_API_URL", "http://127.0.0.1:8080"), Duration.ofSeconds(5));
        DataMatrixEncoder encoder = new DataMatrixEncoder();
        DataMatrixDecoder decoder = new DataMatrixDecoder();
        HttpInventoryLookup records = new HttpInventoryLookup(inventory);
        StickerService stickers = new StickerService(store, encoder, decoder);
        // Users are checked by the inventory service, which holds the accounts; the service key
        // is how the inventory service itself is recognised.
        TokenAccessGuard guard = new TokenAccessGuard(
                new RemoteAuthenticator(inventory), ServiceKey.load(config));

        InetSocketAddress address = new InetSocketAddress(
                config.get("SCANNER_BIND_ADDRESS", "127.0.0.1"),
                config.getInt("SCANNER_PORT", 8081, 0, 65535));
        ApiServer server = new ApiServer(address, List.of(
                new HealthModule(() -> true),
                new ScanController(new ScanService(decoder, records), new EmulatedScanner(store)),
                new StickerController(new GroupStickers(stickers, records)),
                new InternalStickerController(stickers),
                new LabelController(new LabelService(encoder,
                        List.of(new SvgLabelRenderer(), new PdfLabelRenderer(), new PngLabelRenderer())))),
                guard);
        server.start();
        System.getLogger(ScannerGateway.class.getName())
                .log(System.Logger.Level.INFO, "Sticker file: {0}", store.file());
        return new ScannerGateway(server);
    }

    public int port() {
        return server.port();
    }

    @Override
    public void close() {
        server.close();
    }
}
