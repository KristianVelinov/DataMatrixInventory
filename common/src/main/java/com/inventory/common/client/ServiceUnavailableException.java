package com.inventory.common.client;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

/** Another service could not be reached or failed. */
public final class ServiceUnavailableException extends DomainException {

    private static final long serialVersionUID = 1L;

    public ServiceUnavailableException(String service, String reason, Throwable cause) {
        super(ErrorType.UNAVAILABLE, "The " + service + " is unavailable: " + reason, cause);
    }
}
