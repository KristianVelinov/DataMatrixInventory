package com.inventory.client.model;

/** Filters of a document list; {@code null} or blank means no filter. */
public record DocumentQuery(String text, DocumentType type, String itemId, int page, int size) {
}
