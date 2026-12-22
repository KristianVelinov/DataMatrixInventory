package com.inventory.documents.application;

import com.inventory.common.auth.Credentials;
import com.inventory.common.auth.GroupId;
import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.DocumentId;
import com.inventory.documents.domain.DocumentType;
import com.inventory.documents.domain.ItemId;
import java.io.IOException;
import java.io.InputStream;

/**
 * Use cases that change the documents of a group. Where items are involved, the caller's
 * credentials are needed to ask the inventory whether the group has them.
 */
public interface DocumentManagement {

    Document addFile(Credentials caller, NewFile file, InputStream content) throws IOException;

    Document addLink(Credentials caller, NewLink link);

    Document update(
            GroupId group, DocumentId id, long expectedVersion, DocumentType type, String title, String url);

    /** Deletes the document, its links to items and its stored file. */
    void delete(GroupId group, DocumentId id);

    Document attach(Credentials caller, DocumentId id, ItemId item);

    Document detach(GroupId group, DocumentId id, ItemId item);
}
