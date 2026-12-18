package com.inventory.identity.domain;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class MemberNotFoundException extends DomainException {

    private static final long serialVersionUID = 1L;

    public MemberNotFoundException() {
        super(ErrorType.NOT_FOUND, "There is no such member in this group");
    }
}
