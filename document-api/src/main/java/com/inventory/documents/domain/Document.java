package com.inventory.documents.domain;

import com.inventory.common.error.InvalidValueException;
import com.inventory.common.validation.Texts;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * A stored document and the items it belongs to.
 *
 * @param itemIds attached items; changed by attaching and detaching, not by updating
 */
public record Document(
        DocumentId id,
        DocumentType type,
        String title,
        DocumentContent content,
        List<ItemId> itemIds,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public static final int MAX_TITLE_LENGTH = 200;

    public Document {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        title = Texts.required(title, "title", MAX_TITLE_LENGTH);
        Objects.requireNonNull(content, "content");
        itemIds = List.copyOf(itemIds);
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }

    /**
     * The document with new editable fields. A link may point somewhere else; the content of a
     * file never changes, so a new revision of a file is a new document.
     *
     * @param newUrl required for a link, not allowed for a file
     */
    public Document edited(DocumentType newType, String newTitle, String newUrl) {
        DocumentContent newContent = switch (content) {
            case ExternalLink link -> new ExternalLink(newUrl);
            case StoredFile file -> {
                if (newUrl != null) {
                    throw new InvalidValueException("url", "cannot be set on a document that is a file");
                }
                yield file;
            }
        };
        return new Document(id, newType, newTitle, newContent, itemIds, createdAt, updatedAt, version);
    }
}
