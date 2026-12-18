package com.inventory.common.auth;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

/** The caller is known but may not do this. */
public final class ForbiddenException extends DomainException {

    private static final long serialVersionUID = 1L;

    public ForbiddenException(String message) {
        super(ErrorType.FORBIDDEN, message);
    }
}
