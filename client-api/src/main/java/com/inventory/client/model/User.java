package com.inventory.client.model;

import java.util.UUID;

public record User(UUID id, String username, String displayName) {
}
