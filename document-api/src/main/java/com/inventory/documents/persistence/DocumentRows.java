package com.inventory.documents.persistence;

import com.inventory.db.RowMapper;
import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.DocumentContent;
import com.inventory.documents.domain.DocumentId;
import com.inventory.documents.domain.DocumentType;
import com.inventory.documents.domain.ExternalLink;
import com.inventory.documents.domain.FileDescription;
import com.inventory.documents.domain.ItemId;
import com.inventory.documents.domain.StoredFile;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.UUID;

final class DocumentRows {

    /** A select list for the table or sub-query named {@code d}; item IDs come along as an array. */
    static final String COLUMNS = """
            d.id, d.type, d.title, d.url, d.file_name, d.content_type, d.size_bytes, d.sha256,
            d.storage_key, d.created_at, d.updated_at, d.version,
            ARRAY(SELECT l.item_id FROM item_documents l
                   WHERE l.document_id = d.id ORDER BY l.item_id) AS item_ids""";

    static final RowMapper<Document> DOCUMENT = DocumentRows::document;

    private DocumentRows() {
    }

    private static Document document(ResultSet row) throws SQLException {
        String[] itemIds = (String[]) row.getArray("item_ids").getArray();
        return new Document(
                new DocumentId(row.getObject("id", UUID.class)),
                DocumentType.valueOf(row.getString("type")),
                row.getString("title"),
                content(row),
                Arrays.stream(itemIds).map(ItemId::new).toList(),
                row.getObject("created_at", OffsetDateTime.class).toInstant(),
                row.getObject("updated_at", OffsetDateTime.class).toInstant(),
                row.getLong("version"));
    }

    private static DocumentContent content(ResultSet row) throws SQLException {
        String url = row.getString("url");
        if (url != null) {
            return new ExternalLink(url);
        }
        return new StoredFile(
                new FileDescription(row.getString("file_name"), row.getString("content_type")),
                row.getLong("size_bytes"),
                row.getString("sha256"),
                row.getString("storage_key"));
    }
}
