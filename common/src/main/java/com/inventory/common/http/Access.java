package com.inventory.common.http;

/** Who may call a route. */
public enum Access {
    /** Anyone. */
    PUBLIC,
    /** A signed-in account. */
    ACCOUNT,
    /** A member of the group named by the request. The default for {@code GET}. */
    GROUP_READ,
    /** A member who may change the group's records. The default for all other methods. */
    GROUP_WRITE,
    /** Only another of our services. */
    SERVICE
}
