package com.inventory.client.model;

import java.time.Instant;
import java.util.List;

/** A stored file or a link. File fields are {@code null} for a link, {@code url} for a file. */
public record Document(
        String id,
        String type,
        String title,
        String url,
        String fileName,
        String contentType,
        Long sizeBytes,
        String sha256,
        String contentPath,
        List<String> itemIds,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public boolean isFile() {
        return fileName != null;
    }
}
