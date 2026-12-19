package com.inventory.api.box.http;

import com.inventory.api.box.BoxId;
import com.inventory.api.box.application.BoxCatalog;
import com.inventory.api.box.application.BoxManagement;
import com.inventory.api.box.application.BoxOverview;
import com.inventory.common.error.InvalidValueException;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Request;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;
import com.inventory.common.paging.PageQuery;
import com.inventory.common.paging.PageResult;
import java.io.IOException;
import java.util.List;

/** Translates between HTTP and the box use cases. Holds no business rules. */
public final class BoxController implements HttpModule {

    private static final String BASE = "/api/v1/boxes";

    record LocationBody(String location) {
    }

    record BoxListResponse(List<BoxResponse> boxes, int page, int size, long totalItems, long totalPages) {
    }

    private final BoxManagement management;
    private final BoxCatalog catalog;

    public BoxController(BoxManagement management, BoxCatalog catalog) {
        this.management = management;
        this.catalog = catalog;
    }

    @Override
    public void register(Router router) {
        router.get(BASE, this::search)
                .post(BASE, this::create)
                .get(BASE + "/{id}", request -> ok(catalog.get(request.group(), id(request))))
                .put(BASE + "/{id}", this::update)
                .put(BASE + "/{id}/location", this::move)
                .delete(BASE + "/{id}", request -> {
                    management.delete(request.group(), id(request));
                    return Response.noContent();
                });
    }

    private Response search(Request request) {
        PageQuery page = new PageQuery(
                request.queryInt("page", 0),
                request.queryInt("size", PageQuery.DEFAULT_SIZE));
        PageResult<BoxResponse> result = catalog
                .search(request.group(), request.query("q").orElse(null), page)
                .map(BoxResponse::from);
        return Response.ok(new BoxListResponse(
                result.items(), result.page(), result.size(), result.totalItems(), result.totalPages()));
    }

    private Response create(Request request) throws IOException {
        BoxRequest body = request.body(BoxRequest.class);
        if (body.version() != null) {
            throw new InvalidValueException("version", "must not be sent when creating a box");
        }
        BoxOverview box = management.create(request.group(), body.toDetails());
        return Response.created(BASE + "/" + box.box().id(), BoxResponse.from(box));
    }

    private Response update(Request request) throws IOException {
        BoxId id = id(request);
        BoxRequest body = request.body(BoxRequest.class);
        if (body.version() == null) {
            throw new InvalidValueException("version", "is required when updating a box");
        }
        return ok(management.update(request.group(), id, body.version(), body.toDetails()));
    }

    private Response move(Request request) throws IOException {
        BoxId id = id(request);
        return ok(management.move(request.group(), id, request.body(LocationBody.class).location()));
    }

    private static BoxId id(Request request) {
        return new BoxId(request.pathParam("id"));
    }

    private static Response ok(BoxOverview box) {
        return Response.ok(BoxResponse.from(box));
    }
}
