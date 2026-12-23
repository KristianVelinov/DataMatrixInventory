package com.inventory.client.model;

/** @param problem why the service is not usable, or {@code null} */
public record ServiceStatus(String name, String address, boolean up, String problem) {
}
