package com.inventory.documents.http;

import com.inventory.common.error.InvalidValueException;
import com.inventory.common.http.Download;
import com.inventory.common.http.HttpException;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Request;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;
import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;
import com.inventory.documents.application.DocumentCatalog;
import com.inventory.documents.application.DocumentManagement;
import com.inventory.documents.application.DocumentSearchCriteria;
import com.inventory.documents.application.FileTooLargeException;
import com.inventory.documents.application.NewFile;
import com.inventory.documents.application.NewLink;
import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.DocumentId;
import com.inventory.documents.domain.DocumentType;
import com.inventory.documents.domain.ExternalLink;
import com.inventory.documents.domain.FileDescription;
import com.inventory.documents.domain.ItemId;
import com.inventory.documents.domain.StoredFile;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** Translates between HTTP and the document use cases. Holds no business rules. */
public final class DocumentController implements HttpModule {

    static final String BASE = "/api/v1/documents";

    record DocumentListResponse(
            List<DocumentResponse> documents, int page, int size, long totalItems, long totalPages) {
    }

    private final DocumentManagement management;
    private final DocumentCatalog catalog;

    public DocumentController(DocumentManagement management, DocumentCatalog catalog) {
        this.management = management;
        this.catalog = catalog;
    }

    @Override
    public void register(Router router) {
        router.get(BASE, this::search)
                .post(BASE + "/files", this::upload)
                .post(BASE + "/links", this::addLink)
                .get(BASE + "/{id}", request -> ok(catalog.get(request.group(), id(request))))
                .get(BASE + "/{id}/content", this::content)
                .put(BASE + "/{id}", this::update)
                .delete(BASE + "/{id}", request -> {
                    management.delete(request.group(), id(request));
                    return Response.noContent();
                })
                .put(BASE + "/{id}/items/{itemId}",
                        request -> ok(management.attach(
                                request.caller().credentials(), id(request), itemId(request))))
                .delete(BASE + "/{id}/items/{itemId}",
                        request -> ok(management.detach(request.group(), id(request), itemId(request))));
    }

    private Response search(Request request) {
        DocumentSearchCriteria criteria = new DocumentSearchCriteria(
                request.group(),
                request.query("itemId").map(ItemId::new).orElse(null),
                request.query("type").map(DocumentType::parse).orElse(null),
                request.query("q").orElse(null));
        PageQuery page = new PageQuery(
                request.queryInt("page", 0),
                request.queryInt("size", PageQuery.DEFAULT_SIZE));
        PageResult<DocumentResponse> result = catalog.search(criteria, page).map(DocumentResponse::from);
        return Response.ok(new DocumentListResponse(
                result.items(), result.page(), result.size(), result.totalItems(), result.totalPages()));
    }

    /** The body is the file itself; everything about it is in the query string. */
    private Response upload(Request request) throws IOException {
        try {
            NewFile file = new NewFile(
                    new FileDescription(request.query("fileName").orElse(null), fileType(request)),
                    DocumentType.parse(request.query("type").orElse(null)),
                    request.query("title").orElse(null),
                    request.query("itemId").map(value -> List.of(new ItemId(value))).orElse(List.of()));
            return created(management.addFile(request.caller().credentials(), file, request.bodyStream()));
        } catch (FileTooLargeException e) {
            throw new HttpException(413, e.getMessage());
        }
    }

    /** The declared type of an uploaded file. */
    private static String fileType(Request request) {
        String declared = request.contentType().orElse("").toLowerCase(Locale.ROOT);
        // A form upload would be stored with its field headers around the file.
        if (declared.startsWith("multipart/")) {
            throw new HttpException(415, "Send the file itself as the request body, not as a form");
        }
        // What curl and similar tools claim when no type is given.
        return declared.startsWith("application/x-www-form-urlencoded") ? null : declared;
    }

    private Response addLink(Request request) throws IOException {
        LinkRequest body = request.body(LinkRequest.class);
        List<ItemId> items = body.itemIds() == null
                ? List.of()
                : body.itemIds().stream().map(ItemId::new).toList();
        return created(management.addLink(request.caller().credentials(), new NewLink(
                new ExternalLink(body.url()), DocumentType.parse(body.type()), body.title(), items)));
    }

    private Response content(Request request) {
        StoredFile file = catalog.file(request.group(), id(request));
        return Response.download(
                file.description().fileName(),
                new Download(file.description().contentType(), file.sizeBytes(), () -> catalog.open(file)));
    }

    private Response update(Request request) throws IOException {
        DocumentId id = id(request);
        UpdateRequest body = request.body(UpdateRequest.class);
        if (body.version() == null) {
            throw new InvalidValueException("version", "is required when updating a document");
        }
        return ok(management.update(
                request.group(), id, body.version(), DocumentType.parse(body.type()), body.title(), body.url()));
    }

    private static DocumentId id(Request request) {
        return DocumentId.parse(request.pathParam("id"));
    }

    private static ItemId itemId(Request request) {
        return new ItemId(request.pathParam("itemId"));
    }

    private static Response created(Document document) {
        return Response.created(BASE + "/" + document.id(), DocumentResponse.from(document));
    }

    private static Response ok(Document document) {
        return Response.ok(DocumentResponse.from(document));
    }
}
