package com.inventory.documents.application;

import com.inventory.common.auth.GroupId;
import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;
import com.inventory.common.tx.Transactions;
import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.DocumentId;
import com.inventory.documents.domain.DocumentNotFoundException;
import com.inventory.documents.domain.ExternalLink;
import com.inventory.documents.domain.NotAFileException;
import com.inventory.documents.domain.StoredFile;
import java.io.IOException;
import java.io.InputStream;

public final class DocumentQueryService implements DocumentCatalog {

    private final Transactions transactions;
    private final DocumentRepository documents;
    private final DocumentSearch search;
    private final BlobStore blobs;

    public DocumentQueryService(
            Transactions transactions, DocumentRepository documents, DocumentSearch search, BlobStore blobs) {
        this.transactions = transactions;
        this.documents = documents;
        this.search = search;
        this.blobs = blobs;
    }

    @Override
    public Document get(GroupId group, DocumentId id) {
        return transactions.read(
                () -> documents.findById(group, id).orElseThrow(() -> new DocumentNotFoundException(id)));
    }

    @Override
    public PageResult<Document> search(DocumentSearchCriteria criteria, PageQuery page) {
        return transactions.read(() -> search.search(criteria, page));
    }

    @Override
    public StoredFile file(GroupId group, DocumentId id) {
        return switch (get(group, id).content()) {
            case StoredFile file -> file;
            case ExternalLink link -> throw new NotAFileException(id, link.url());
        };
    }

    @Override
    public InputStream open(StoredFile file) throws IOException {
        return blobs.open(file.storageKey());
    }
}
