package com.inventory.identity.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class BadCredentialsException extends DomainException {

    private static final long serialVersionUID = 1L;

    public BadCredentialsException() {
        super(ErrorType.UNAUTHENTICATED, "Wrong username or password");
    }
}
