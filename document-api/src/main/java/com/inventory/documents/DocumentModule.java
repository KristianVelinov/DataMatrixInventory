package com.inventory.documents;

import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Router;
import com.inventory.db.Database;
import com.inventory.db.Migrations;
import com.inventory.documents.application.BlobStore;
import com.inventory.documents.application.DocumentCommandService;
import com.inventory.documents.application.DocumentQueryService;
import com.inventory.documents.application.DocumentRepository;
import com.inventory.documents.application.ItemDirectory;
import com.inventory.documents.http.DocumentController;
import com.inventory.documents.persistence.JdbcDocumentRepository;
import com.inventory.documents.persistence.JdbcDocumentSearch;
import java.util.List;

/** Composition root of the document feature: the only place that chooses implementations. */
public final class DocumentModule implements HttpModule {

    public static final Migrations MIGRATIONS = new Migrations(
            "documents",
            "db/migration/documents",
            List.of("V001__documents.sql", "V002__group_ownership.sql", "V003__detach_deleted_items.sql"));

    private final DocumentController controller;

    public DocumentModule(Database database, BlobStore blobs, ItemDirectory items, long maxFileBytes) {
        DocumentRepository repository = new JdbcDocumentRepository(database);
        this.controller = new DocumentController(
                new DocumentCommandService(database, repository, blobs, items, maxFileBytes),
                new DocumentQueryService(database, repository, new JdbcDocumentSearch(database), blobs));
    }

    @Override
    public void register(Router router) {
        controller.register(router);
    }
}
