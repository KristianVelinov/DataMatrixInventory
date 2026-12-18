package com.inventory.identity.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class LastOwnerException extends DomainException {

    private static final long serialVersionUID = 1L;

    public LastOwnerException() {
        super(ErrorType.CONFLICT, "A group must keep an owner; make another member an owner first, or delete the group");
    }
}
