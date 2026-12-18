package com.inventory.common.error;

/** Transport-independent classification of an expected failure. */
public enum ErrorType {
    /** The input breaks a rule. */
    INVALID,
    /** The caller has not proved who they are. */
    UNAUTHENTICATED,
    /** The caller is known but not allowed. */
    FORBIDDEN,
    /** The requested record does not exist. */
    NOT_FOUND,
    /** The request clashes with the current state of the data. */
    CONFLICT,
    /** The input is well formed but cannot be processed, e.g. it refers to something unknown. */
    UNPROCESSABLE,
    /** Another service or resource that is needed cannot be reached; retrying may help. */
    UNAVAILABLE,
    /** Too many failed attempts; wait before trying again. */
    TOO_MANY_ATTEMPTS
}
