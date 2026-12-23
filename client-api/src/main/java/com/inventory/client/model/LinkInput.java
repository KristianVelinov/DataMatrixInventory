package com.inventory.client.model;

import java.util.List;

public record LinkInput(String url, DocumentType type, String title, List<String> itemIds) {
}
