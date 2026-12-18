package com.inventory.common.http;

import com.inventory.common.auth.Caller;
import java.util.function.UnaryOperator;

/** Decides, before a handler runs, whether the request may reach it. */
@FunctionalInterface
public interface AccessGuard {

    /**
     * @param header looks up a request header; returns {@code null} when absent
     * @return who is calling, as far as {@code access} requires
     */
    Caller check(Access access, UnaryOperator<String> header);

    /** For a server without any protected route: anything else is refused. */
    static AccessGuard publicOnly() {
        return (access, header) -> {
            if (access != Access.PUBLIC) {
                throw new HttpException(403, "This server accepts no authenticated requests");
            }
            return Caller.anonymous();
        };
    }
}
