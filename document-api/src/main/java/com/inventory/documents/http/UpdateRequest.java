package com.inventory.documents.http;

record UpdateRequest(Long version, String type, String title, String url) {
}
