package com.inventory.documents.application;

import com.inventory.common.auth.GroupId;
import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;
import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.DocumentId;
import com.inventory.documents.domain.StoredFile;
import java.io.IOException;
import java.io.InputStream;

/** Use cases that only read documents. Another group's documents do not exist. */
public interface DocumentCatalog {

    Document get(GroupId group, DocumentId id);

    PageResult<Document> search(DocumentSearchCriteria criteria, PageQuery page);

    /** The file of a document. */
    StoredFile file(GroupId group, DocumentId id);

    InputStream open(StoredFile file) throws IOException;
}
