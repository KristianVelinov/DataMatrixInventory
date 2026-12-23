package com.inventory.client.model;

import java.util.List;

public record DocumentPage(List<Document> documents, int page, int size, long totalItems, long totalPages) {
}
