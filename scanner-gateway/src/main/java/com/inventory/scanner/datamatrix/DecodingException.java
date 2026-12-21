package com.inventory.scanner.datamatrix;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

/** The data is not a readable Data Matrix symbol. */
public final class DecodingException extends DomainException {

    private static final long serialVersionUID = 1L;

    public DecodingException(String message) {
        super(ErrorType.UNPROCESSABLE, message);
    }
}
