package com.inventory.api.box;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

/** A request refers to a box that does not exist. */
public final class UnknownBoxException extends DomainException {

    private static final long serialVersionUID = 1L;

    public UnknownBoxException(BoxId id) {
        super(ErrorType.UNPROCESSABLE, "Box " + id + " does not exist");
    }
}
