package com.inventory.documents.application;

import com.inventory.common.auth.GroupId;
import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.DocumentContent;
import com.inventory.documents.domain.DocumentId;
import com.inventory.documents.domain.DocumentType;
import com.inventory.documents.domain.DocumentVersionConflictException;
import com.inventory.documents.domain.ItemId;
import java.util.Optional;

/** Storage of document records and their links to items. */
public interface DocumentRepository {

    Optional<Document> findById(GroupId group, DocumentId id);

    void insert(GroupId group, DocumentId id, DocumentType type, String title, DocumentContent content);

    /** @throws DocumentVersionConflictException if the stored version differs from the document's */
    void update(GroupId group, Document document);

    void delete(GroupId group, DocumentId id);

    /** Does nothing if already attached. */
    void attach(GroupId group, DocumentId document, ItemId item);

    /** Does nothing if not attached. */
    void detach(GroupId group, DocumentId document, ItemId item);
}
