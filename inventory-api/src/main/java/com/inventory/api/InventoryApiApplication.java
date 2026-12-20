package com.inventory.api;

import com.inventory.common.config.Config;
import java.io.IOException;

public final class InventoryApiApplication {

    private InventoryApiApplication() {
    }

    public static void main(String[] args) throws IOException {
        InventoryApi api = InventoryApi.start(Config.fromEnvironment());
        Runtime.getRuntime().addShutdownHook(new Thread(api::close, "shutdown"));
    }
}
