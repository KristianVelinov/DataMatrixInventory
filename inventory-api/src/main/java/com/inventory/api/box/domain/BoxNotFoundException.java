package com.inventory.api.box.domain;

import com.inventory.api.box.BoxId;
import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

public final class BoxNotFoundException extends DomainException {

    private static final long serialVersionUID = 1L;

    public BoxNotFoundException(BoxId id) {
        super(ErrorType.NOT_FOUND, "Box " + id + " does not exist");
    }
}
