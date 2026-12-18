package com.inventory.identity.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class UnknownInviteCodeException extends DomainException {

    private static final long serialVersionUID = 1L;

    public UnknownInviteCodeException() {
        super(ErrorType.UNPROCESSABLE, "No group has this invite code");
    }
}
