package com.inventory.documents;

import com.inventory.common.config.Config;
import java.io.IOException;

public final class DocumentApiApplication {

    private DocumentApiApplication() {
    }

    public static void main(String[] args) throws IOException {
        DocumentApi api = DocumentApi.start(Config.fromEnvironment());
        Runtime.getRuntime().addShutdownHook(new Thread(api::close, "shutdown"));
    }
}
