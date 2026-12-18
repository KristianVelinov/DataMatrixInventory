package com.inventory.identity.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class TooManyAttemptsException extends DomainException {

    private static final long serialVersionUID = 1L;

    public TooManyAttemptsException(long minutes) {
        super(ErrorType.TOO_MANY_ATTEMPTS, "Too many failed attempts; try again in " + minutes + " minute(s)");
    }
}
