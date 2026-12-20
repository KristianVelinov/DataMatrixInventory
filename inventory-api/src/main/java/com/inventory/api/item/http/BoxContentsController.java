package com.inventory.api.item.http;

import com.inventory.api.box.BoxDirectory;
import com.inventory.api.box.BoxId;
import com.inventory.api.box.domain.BoxNotFoundException;
import com.inventory.api.item.application.ItemCatalog;
import com.inventory.api.item.application.ItemSearchCriteria;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Request;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;

/** {@code GET /api/v1/boxes/{id}/items}. Part of the item feature: the answer is a list of items. */
public final class BoxContentsController implements HttpModule {

    private final ItemCatalog catalog;
    private final BoxDirectory boxes;

    public BoxContentsController(ItemCatalog catalog, BoxDirectory boxes) {
        this.catalog = catalog;
        this.boxes = boxes;
    }

    @Override
    public void register(Router router) {
        router.get("/api/v1/boxes/{id}/items", this::contents);
    }

    private Response contents(Request request) {
        BoxId id = new BoxId(request.pathParam("id"));
        // An empty list and a box that does not exist are different answers.
        if (!boxes.exists(request.group(), id)) {
            throw new BoxNotFoundException(id);
        }
        ItemSearchCriteria criteria = new ItemSearchCriteria(
                request.group(), null, null, null, id, ItemListParameters.archive(request));
        return Response.ok(ItemListResponse.from(catalog.search(criteria, ItemListParameters.page(request))));
    }
}
