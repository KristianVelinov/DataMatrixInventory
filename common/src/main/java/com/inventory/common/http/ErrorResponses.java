package com.inventory.common.http;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.InvalidValueException;
import java.lang.System.Logger.Level;
import java.util.HashMap;
import java.util.Map;

/** Turns any exception into a problem response without leaking internal details. */
final class ErrorResponses {

    private static final System.Logger LOG = System.getLogger(ErrorResponses.class.getName());

    private ErrorResponses() {
    }

    static Response from(Throwable error) {
        if (error instanceof HttpException http) {
            return problem(http.status(), http.getMessage(), null, http.headers());
        }
        if (error instanceof DomainException domain) {
            int status = switch (domain.type()) {
                case INVALID -> 400;
                case UNAUTHENTICATED -> 401;
                case FORBIDDEN -> 403;
                case NOT_FOUND -> 404;
                case CONFLICT -> 409;
                case UNPROCESSABLE -> 422;
                case UNAVAILABLE -> 503;
                case TOO_MANY_ATTEMPTS -> 429;
            };
            String field = domain instanceof InvalidValueException invalid ? invalid.field() : null;
            Map<String, String> headers = status == 401 ? Map.of("WWW-Authenticate", "Bearer") : Map.of();
            return problem(status, domain.getMessage(), field, headers);
        }
        LOG.log(Level.ERROR, "Unhandled error while serving a request", error);
        return problem(500, "An unexpected error occurred", null, Map.of());
    }

    private static Response problem(int status, String detail, String field, Map<String, String> headers) {
        Map<String, String> all = new HashMap<>(headers);
        all.put("Content-Type", "application/problem+json");
        return new Response(status, all, Problem.of(status, detail, field));
    }
}
