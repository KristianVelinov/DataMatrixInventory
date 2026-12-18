package com.inventory.common.auth;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class UnauthenticatedException extends DomainException {

    private static final long serialVersionUID = 1L;

    public UnauthenticatedException(String message) {
        super(ErrorType.UNAUTHENTICATED, message);
    }
}
