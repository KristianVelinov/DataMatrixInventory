package com.inventory.scanner;

import com.inventory.common.config.Config;
import java.io.IOException;

public final class ScannerGatewayApplication {

    private ScannerGatewayApplication() {
    }

    public static void main(String[] args) throws IOException {
        ScannerGateway gateway = ScannerGateway.start(Config.fromEnvironment());
        Runtime.getRuntime().addShutdownHook(new Thread(gateway::close, "shutdown"));
    }
}
