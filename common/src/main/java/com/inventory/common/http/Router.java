package com.inventory.common.http;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Maps a method and a path template such as {@code /items/{id}} to a handler. */
public final class Router {

    /** The route chosen for a request, with the values captured from its path. */
    public record Match(Access access, RouteHandler handler, Map<String, String> pathParams) {
    }

    private record Route(String method, List<String> segments, Access access, RouteHandler handler) {
    }

    private final List<Route> routes = new ArrayList<>();

    /* A route is protected unless it says otherwise: reading needs membership of the group,
       everything else the right to change it. */

    public Router get(String template, RouteHandler handler) {
        return add("GET", template, Access.GROUP_READ, handler);
    }

    public Router get(String template, Access access, RouteHandler handler) {
        return add("GET", template, access, handler);
    }

    public Router post(String template, RouteHandler handler) {
        return add("POST", template, Access.GROUP_WRITE, handler);
    }

    public Router post(String template, Access access, RouteHandler handler) {
        return add("POST", template, access, handler);
    }

    public Router put(String template, RouteHandler handler) {
        return add("PUT", template, Access.GROUP_WRITE, handler);
    }

    public Router put(String template, Access access, RouteHandler handler) {
        return add("PUT", template, access, handler);
    }

    public Router delete(String template, RouteHandler handler) {
        return add("DELETE", template, Access.GROUP_WRITE, handler);
    }

    public Router delete(String template, Access access, RouteHandler handler) {
        return add("DELETE", template, access, handler);
    }

    private Router add(String method, String template, Access access, RouteHandler handler) {
        List<String> segments = split(template);
        boolean duplicate = routes.stream()
                .anyMatch(route -> route.method().equals(method) && route.segments().equals(segments));
        if (duplicate) {
            throw new IllegalStateException("Route registered twice: " + method + " " + template);
        }
        routes.add(new Route(method, segments, access, handler));
        return this;
    }

    /** Routes are tried in registration order. */
    public Match match(String method, String path) {
        List<String> segments = split(path);
        TreeSet<String> allowed = new TreeSet<>();
        for (Route route : routes) {
            Map<String, String> params = capture(route.segments(), segments);
            if (params == null) {
                continue;
            }
            if (route.method().equals(method)) {
                return new Match(route.access(), route.handler(), params);
            }
            allowed.add(route.method());
        }
        if (allowed.isEmpty()) {
            throw new HttpException(404, "No such resource");
        }
        throw new HttpException(405, "Method not allowed", Map.of("Allow", String.join(", ", allowed)));
    }

    private static Map<String, String> capture(List<String> template, List<String> path) {
        if (template.size() != path.size()) {
            return null;
        }
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 0; i < template.size(); i++) {
            String expected = template.get(i);
            String actual = path.get(i);
            if (expected.startsWith("{") && expected.endsWith("}")) {
                params.put(expected.substring(1, expected.length() - 1), actual);
            } else if (!expected.equals(actual)) {
                return null;
            }
        }
        return params;
    }

    private static List<String> split(String path) {
        return path.chars().allMatch(c -> c == '/')
                ? List.of()
                : List.of(path.substring(path.startsWith("/") ? 1 : 0).split("/", -1));
    }
}
