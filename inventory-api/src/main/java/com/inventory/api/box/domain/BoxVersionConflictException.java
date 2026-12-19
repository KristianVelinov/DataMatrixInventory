package com.inventory.api.box.domain;

import com.inventory.api.box.BoxId;
import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class BoxVersionConflictException extends DomainException {

    private static final long serialVersionUID = 1L;

    public BoxVersionConflictException(BoxId id) {
        super(ErrorType.CONFLICT, "Box " + id + " was changed by someone else; reload it and try again");
    }
}
