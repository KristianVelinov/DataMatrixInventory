package com.inventory.documents.application;

public final class FileTooLargeException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public FileTooLargeException(long maxBytes) {
        super("The file is larger than the limit of " + maxBytes / (1024 * 1024) + " MB");
    }
}
