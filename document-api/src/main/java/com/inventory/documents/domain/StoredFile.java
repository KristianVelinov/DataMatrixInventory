package com.inventory.documents.domain;

import java.util.Objects;

/**
 * A file in the file storage.
 *
 * @param sha256     checksum of the content, in hexadecimal
 * @param storageKey where the storage keeps it; not shown to clients
 */
public record StoredFile(FileDescription description, long sizeBytes, String sha256, String storageKey)
        implements DocumentContent {

    public StoredFile {
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(sha256, "sha256");
        Objects.requireNonNull(storageKey, "storageKey");
    }
}
