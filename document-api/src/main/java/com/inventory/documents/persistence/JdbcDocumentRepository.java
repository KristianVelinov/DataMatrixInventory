package com.inventory.documents.persistence;

import com.inventory.common.auth.GroupId;
import com.inventory.db.Database;
import com.inventory.documents.application.DocumentRepository;
import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.DocumentContent;
import com.inventory.documents.domain.DocumentId;
import com.inventory.documents.domain.DocumentType;
import com.inventory.documents.domain.DocumentVersionConflictException;
import com.inventory.documents.domain.ExternalLink;
import com.inventory.documents.domain.ItemId;
import com.inventory.documents.domain.StoredFile;
import java.util.Optional;

public final class JdbcDocumentRepository implements DocumentRepository {

    private final Database database;

    public JdbcDocumentRepository(Database database) {
        this.database = database;
    }

    @Override
    public Optional<Document> findById(GroupId group, DocumentId id) {
        return database.sql("SELECT " + DocumentRows.COLUMNS
                        + " FROM documents d WHERE d.id = :id AND d.group_id = :group")
                .param("id", id.value())
                .param("group", group.value())
                .optional(DocumentRows.DOCUMENT);
    }

    @Override
    public void insert(GroupId group, DocumentId id, DocumentType type, String title, DocumentContent content) {
        StoredFile file = content instanceof StoredFile stored ? stored : null;
        String url = content instanceof ExternalLink link ? link.url() : null;
        database.sql("""
                INSERT INTO documents (id, group_id, type, title, url, file_name, content_type, size_bytes,
                                       sha256, storage_key)
                VALUES (:id, :group, :type, :title, :url, :fileName, :contentType, :size, :sha256, :storageKey)""")
                .param("id", id.value())
                .param("group", group.value())
                .param("type", type.name())
                .param("title", title)
                .param("url", url)
                .param("fileName", file == null ? null : file.description().fileName())
                .param("contentType", file == null ? null : file.description().contentType())
                .param("size", file == null ? null : file.sizeBytes())
                .param("sha256", file == null ? null : file.sha256())
                .param("storageKey", file == null ? null : file.storageKey())
                .update();
    }

    @Override
    public void update(GroupId group, Document document) {
        // Only these columns can be edited; updated_at is set by a database trigger.
        int updated = database.sql("""
                UPDATE documents
                   SET type = :type, title = :title, url = :url, version = version + 1
                 WHERE id = :id AND group_id = :group AND version = :version""")
                .param("id", document.id().value())
                .param("group", group.value())
                .param("version", document.version())
                .param("type", document.type().name())
                .param("title", document.title())
                .param("url", document.content() instanceof ExternalLink link ? link.url() : null)
                .update();
        if (updated == 0) {
            throw new DocumentVersionConflictException(document.id());
        }
    }

    @Override
    public void delete(GroupId group, DocumentId id) {
        // item_documents rows go with it (ON DELETE CASCADE).
        database.sql("DELETE FROM documents WHERE id = :id AND group_id = :group")
                .param("id", id.value())
                .param("group", group.value())
                .update();
    }

    @Override
    public void attach(GroupId group, DocumentId document, ItemId item) {
        // The foreign keys require the item and the document to be of this group.
        database.sql("""
                INSERT INTO item_documents (item_id, document_id, group_id)
                VALUES (:item, :document, :group)
                ON CONFLICT DO NOTHING""")
                .param("group", group.value())
                .param("item", item.value())
                .param("document", document.value())
                .update();
    }

    @Override
    public void detach(GroupId group, DocumentId document, ItemId item) {
        database.sql("""
                DELETE FROM item_documents
                 WHERE item_id = :item AND document_id = :document AND group_id = :group""")
                .param("group", group.value())
                .param("item", item.value())
                .param("document", document.value())
                .update();
    }
}
