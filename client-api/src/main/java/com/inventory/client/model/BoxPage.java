package com.inventory.client.model;

import java.util.List;

public record BoxPage(List<Box> boxes, int page, int size, long totalItems, long totalPages) {
}
