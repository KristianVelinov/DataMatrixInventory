package com.inventory.client.model;

import java.nio.file.Path;

/**
 * @param title  the file name is used if blank
 * @param itemId an item to attach the document to, or {@code null}
 */
public record FileUpload(Path file, DocumentType type, String title, String itemId) {
}
