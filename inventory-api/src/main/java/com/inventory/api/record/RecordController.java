package com.inventory.api.record;

import com.inventory.common.error.InvalidValueException;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;
import java.util.List;

/** {@code GET /api/v1/records/{id}}: what a scanned ID refers to, item or box. */
public final class RecordController implements HttpModule {

    record RecordResponse(String id, String type, Object record) {
    }

    private final List<RecordResolver> resolvers;

    public RecordController(List<RecordResolver> resolvers) {
        this.resolvers = List.copyOf(resolvers);
    }

    @Override
    public void register(Router router) {
        router.get("/api/v1/records/{id}", request -> {
            String id = request.pathParam("id");
            RecordResolver resolver = resolvers.stream()
                    .filter(candidate -> candidate.handles(id))
                    .findFirst()
                    .orElseThrow(() -> new InvalidValueException("id", "is not an item or box ID"));
            return Response.ok(new RecordResponse(id, resolver.type(), resolver.find(request.group(), id)));
        });
    }
}
