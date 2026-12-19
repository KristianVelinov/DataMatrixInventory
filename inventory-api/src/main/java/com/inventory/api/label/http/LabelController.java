package com.inventory.api.label.http;

import com.inventory.api.label.LabelService;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;
import java.util.List;

public final class LabelController implements HttpModule {

    record LabelListResponse(List<String> ids) {
    }

    private final LabelService labels;

    public LabelController(LabelService labels) {
        this.labels = labels;
    }

    @Override
    public void register(Router router) {
        // The scanner gateway asks this to know which stickers are the group's own.
        router.get("/api/v1/labels",
                        request -> Response.ok(new LabelListResponse(labels.idsOf(request.group()))))
                .post("/api/v1/labels/refresh",
                        request -> Response.ok(labels.refresh(request.group())));
    }
}
