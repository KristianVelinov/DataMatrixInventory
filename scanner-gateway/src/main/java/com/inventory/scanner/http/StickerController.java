package com.inventory.scanner.http;

import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;
import com.inventory.scanner.sticker.GroupStickers;
import com.inventory.scanner.sticker.StickerInfo;
import java.util.List;
import java.util.Map;

/** A group's view of the emulated sticker file. */
public final class StickerController implements HttpModule {

    private static final String BASE = "/api/v1/stickers";

    record StickerList(List<StickerInfo> stickers) {
    }

    private final GroupStickers stickers;

    public StickerController(GroupStickers stickers) {
        this.stickers = stickers;
    }

    @Override
    public void register(Router router) {
        router.get(BASE, request -> Response.ok(new StickerList(stickers.list(request.caller().credentials()))))
                .put(BASE + "/{id}", request -> {
                    String id = request.pathParam("id");
                    boolean added = stickers.add(request.caller().credentials(), id);
                    return Response.ok(Map.of("id", id, "added", added));
                })
                .delete(BASE + "/{id}", request -> {
                    String id = request.pathParam("id");
                    boolean removed = stickers.remove(request.caller().credentials(), id);
                    return Response.ok(Map.of("id", id, "removed", removed));
                });
    }
}
