package com.inventory.api.item.http;

import com.inventory.api.box.BoxId;
import com.inventory.api.item.application.ItemCatalog;
import com.inventory.api.item.application.ItemManagement;
import com.inventory.api.item.application.ItemSearchCriteria;
import com.inventory.api.item.domain.Item;
import com.inventory.api.item.domain.ItemId;
import com.inventory.common.error.InvalidValueException;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Request;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;
import java.io.IOException;

/** Translates between HTTP and the item use cases. Holds no business rules. */
public final class ItemController implements HttpModule {

    private static final String BASE = "/api/v1/items";

    private final ItemManagement management;
    private final ItemCatalog catalog;

    public ItemController(ItemManagement management, ItemCatalog catalog) {
        this.management = management;
        this.catalog = catalog;
    }

    @Override
    public void register(Router router) {
        router.get(BASE, this::search)
                .post(BASE, this::create)
                .get(BASE + "/{id}", this::get)
                .put(BASE + "/{id}", this::update)
                .put(BASE + "/{id}/placement", this::move)
                .delete(BASE + "/{id}", this::delete)
                .post(BASE + "/{id}/archive",
                        request -> ok(management.archive(request.group(), id(request))))
                .post(BASE + "/{id}/restore",
                        request -> ok(management.restore(request.group(), id(request))));
    }

    private Response search(Request request) {
        ItemSearchCriteria criteria = new ItemSearchCriteria(
                request.group(),
                request.query("q").orElse(null),
                request.query("category").orElse(null),
                request.query("manufacturer").orElse(null),
                request.query("boxId").map(BoxId::new).orElse(null),
                ItemListParameters.archive(request));
        return Response.ok(ItemListResponse.from(catalog.search(criteria, ItemListParameters.page(request))));
    }

    private Response get(Request request) {
        return ok(catalog.get(request.group(), id(request)));
    }

    private Response create(Request request) throws IOException {
        ItemRequest body = request.body(ItemRequest.class);
        if (body.version() != null) {
            throw new InvalidValueException("version", "must not be sent when creating an item");
        }
        Item item = management.create(request.group(), body.toDetails());
        return Response.created(BASE + "/" + item.id(), ItemResponse.from(item));
    }

    private Response update(Request request) throws IOException {
        ItemId id = id(request);
        ItemRequest body = request.body(ItemRequest.class);
        if (body.version() == null) {
            throw new InvalidValueException("version", "is required when updating an item");
        }
        return ok(management.update(request.group(), id, body.version(), body.toDetails()));
    }

    private Response move(Request request) throws IOException {
        ItemId id = id(request);
        return ok(management.move(request.group(), id, request.body(PlacementBody.class).toDomain()));
    }

    private Response delete(Request request) {
        management.delete(request.group(), id(request));
        return Response.noContent();
    }

    private static ItemId id(Request request) {
        return new ItemId(request.pathParam("id"));
    }

    private static Response ok(Item item) {
        return Response.ok(ItemResponse.from(item));
    }
}
