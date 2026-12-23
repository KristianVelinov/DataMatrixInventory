package com.inventory.client.model;

import java.util.List;

public record ItemPage(List<ItemRow> items, int page, int size, long totalItems, long totalPages) {
}
