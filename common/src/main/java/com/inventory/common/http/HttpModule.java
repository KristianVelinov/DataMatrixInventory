package com.inventory.common.http;

/** A feature that contributes routes. A service is assembled from one or more modules. */
@FunctionalInterface
public interface HttpModule {
    void register(Router router);
}
