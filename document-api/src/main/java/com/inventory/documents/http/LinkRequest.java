package com.inventory.documents.http;

import java.util.List;

record LinkRequest(String url, String type, String title, List<String> itemIds) {
}
