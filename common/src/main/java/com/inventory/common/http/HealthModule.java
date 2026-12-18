package com.inventory.common.http;

import java.util.Map;
import java.util.function.BooleanSupplier;

/** {@code GET /health}, for monitoring and, later, container health checks. */
public final class HealthModule implements HttpModule {

    private final BooleanSupplier healthy;

    public HealthModule(BooleanSupplier healthy) {
        this.healthy = healthy;
    }

    @Override
    public void register(Router router) {
        router.get("/health", Access.PUBLIC, request -> healthy.getAsBoolean()
                ? Response.ok(Map.of("status", "UP"))
                : new Response(503, Map.of(), Map.of("status", "DOWN")));
    }
}
