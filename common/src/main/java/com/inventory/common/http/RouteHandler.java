package com.inventory.common.http;

import java.io.IOException;

@FunctionalInterface
public interface RouteHandler {
    Response handle(Request request) throws IOException;
}
