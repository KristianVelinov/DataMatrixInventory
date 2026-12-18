package com.inventory.common.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.junit.jupiter.api.Test;

class RouterTest {

    private final RouteHandler read = request -> Response.ok("read");
    private final RouteHandler write = request -> Response.ok("write");
    private final Router router = new Router().get("/things/{id}", read).put("/things/{id}", write);

    @Test
    void capturesPathParameters() {
        Router.Match match = router.match("GET", "/things/42");

        assertSame(read, match.handler());
        assertEquals(Map.of("id", "42"), match.pathParams());
    }

    @Test
    void unknownPathIsNotFound() {
        assertEquals(404, assertThrows(HttpException.class, () -> router.match("GET", "/other")).status());
        assertEquals(404, assertThrows(HttpException.class, () -> router.match("GET", "/things/1/x")).status());
    }

    @Test
    void wrongMethodListsTheAllowedOnes() {
        HttpException error = assertThrows(HttpException.class, () -> router.match("DELETE", "/things/1"));

        assertEquals(405, error.status());
        assertEquals("GET, PUT", error.headers().get("Allow"));
    }

    @Test
    void rejectsDuplicateRoutes() {
        assertThrows(IllegalStateException.class, () -> router.get("/things/{id}", write));
    }
}
