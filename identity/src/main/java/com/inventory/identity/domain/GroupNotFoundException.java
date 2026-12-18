package com.inventory.identity.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class GroupNotFoundException extends DomainException {

    private static final long serialVersionUID = 1L;

    public GroupNotFoundException() {
        super(ErrorType.NOT_FOUND, "There is no such group");
    }
}
