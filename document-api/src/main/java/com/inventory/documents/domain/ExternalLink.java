package com.inventory.documents.domain;

import com.inventory.common.error.InvalidValueException;
import com.inventory.common.validation.Texts;
import java.net.URI;
import java.net.URISyntaxException;

/** A web page or file hosted elsewhere. Only HTTPS is accepted. The target is never fetched. */
public record ExternalLink(String url) implements DocumentContent {

    public ExternalLink {
        url = Texts.required(url, "url", 2048);
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw new InvalidValueException("url", "is not a valid web address");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new InvalidValueException("url", "must start with https://");
        }
        // getRawAuthority also covers host names written in other alphabets.
        if (uri.getRawAuthority() == null || uri.getRawAuthority().startsWith(":")) {
            throw new InvalidValueException("url", "must name a host");
        }
        if (uri.getRawUserInfo() != null || uri.getRawAuthority().contains("@")) {
            throw new InvalidValueException("url", "must not contain a user name or password");
        }
    }
}
