package com.inventory.common.http;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

/** A response body sent as raw bytes instead of JSON. */
public record Download(String contentType, long length, Source source) {

    /** Opens the content when the response is about to be sent. */
    @FunctionalInterface
    public interface Source {
        InputStream open() throws IOException;
    }

    public static Download of(String contentType, byte[] bytes) {
        return new Download(contentType, bytes.length, () -> new ByteArrayInputStream(bytes));
    }
}
