package com.inventory.scanner.http;

import com.inventory.common.error.InvalidValueException;
import com.inventory.common.http.Access;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Request;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;
import com.inventory.scanner.sticker.StickerService;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * How the inventory service keeps the sticker file in step with its records. It reaches every
 * group's stickers, so only a holder of the service key may use it.
 */
public final class InternalStickerController implements HttpModule {

    private static final String BASE = "/internal/v1/stickers";
    /** Room for about a million IDs. */
    private static final int MAX_SYNC_BYTES = 16 * 1024 * 1024;

    record SyncRequest(List<String> ids) {
    }

    private final StickerService stickers;

    public InternalStickerController(StickerService stickers) {
        this.stickers = stickers;
    }

    @Override
    public void register(Router router) {
        router.put(BASE, Access.SERVICE, this::synchronise)
                .put(BASE + "/{id}", Access.SERVICE, request -> {
                    String id = request.pathParam("id");
                    return Response.ok(Map.of("id", id, "added", stickers.add(id)));
                })
                .delete(BASE + "/{id}", Access.SERVICE, request -> {
                    String id = request.pathParam("id");
                    return Response.ok(Map.of("id", id, "removed", stickers.remove(id)));
                });
    }

    private Response synchronise(Request request) throws IOException {
        SyncRequest body = request.body(SyncRequest.class, MAX_SYNC_BYTES);
        // An empty list is valid and clears the file, so a missing one must not mean the same.
        if (body.ids() == null) {
            throw new InvalidValueException("ids", "is required");
        }
        return Response.ok(stickers.synchronise(body.ids()));
    }
}
