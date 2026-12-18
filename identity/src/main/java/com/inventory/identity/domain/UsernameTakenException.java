package com.inventory.identity.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class UsernameTakenException extends DomainException {

    private static final long serialVersionUID = 1L;

    public UsernameTakenException(Username username) {
        super(ErrorType.CONFLICT, "The username " + username + " is already taken");
    }
}
