package com.inventory.documents.http;

import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.ExternalLink;
import com.inventory.documents.domain.ItemId;
import com.inventory.documents.domain.StoredFile;
import java.time.Instant;
import java.util.List;

/**
 * Public JSON form of a document. File fields are {@code null} for a link and {@code url} is
 * {@code null} for a file.
 */
record DocumentResponse(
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

    static DocumentResponse from(Document document) {
        StoredFile file = document.content() instanceof StoredFile stored ? stored : null;
        String id = document.id().toString();
        return new DocumentResponse(
                id,
                document.type().name(),
                document.title(),
                document.content() instanceof ExternalLink link ? link.url() : null,
                file == null ? null : file.description().fileName(),
                file == null ? null : file.description().contentType(),
                file == null ? null : file.sizeBytes(),
                file == null ? null : file.sha256(),
                file == null ? null : DocumentController.BASE + "/" + id + "/content",
                document.itemIds().stream().map(ItemId::value).toList(),
                document.createdAt(),
                document.updatedAt(),
                document.version());
    }
}
