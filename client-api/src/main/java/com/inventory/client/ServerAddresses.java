package com.inventory.client;

import java.net.URI;

/** Where the three services are. */
public record ServerAddresses(String inventory, String scanner, String documents) {

    public static final ServerAddresses LOCAL = new ServerAddresses(
            "http://127.0.0.1:8080", "http://127.0.0.1:8081", "http://127.0.0.1:8082");

    /** @throws IllegalArgumentException with a readable message if an address is unusable */
    public ServerAddresses {
        inventory = clean(inventory, "inventory service");
        scanner = clean(scanner, "scanner gateway");
        documents = clean(documents, "document service");
    }

    private static String clean(String address, String name) {
        String text = address == null ? "" : address.strip().replaceAll("/+$", "");
        if (!text.contains("://")) {
            text = "http://" + text;
        }
        try {
            URI uri = URI.create(text);
            if (uri.getHost() != null && uri.getScheme().matches("(?i)https?")) {
                return text;
            }
        } catch (IllegalArgumentException invalid) {
            // Reported below.
        }
        throw new IllegalArgumentException("The address of the " + name + " is not valid: " + address);
    }
}
