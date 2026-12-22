package com.inventory.documents.domain;

import com.inventory.common.error.InvalidValueException;
import com.inventory.common.validation.Texts;
import java.util.Locale;
import java.util.regex.Pattern;

/** What the uploader says about a file. An instance is always valid. */
public record FileDescription(String fileName, String contentType) {

    private static final String DEFAULT_TYPE = "application/octet-stream";
    private static final Pattern MEDIA_TYPE =
            Pattern.compile("[a-z0-9][a-z0-9!#$&^_.+-]*/[a-z0-9][a-z0-9!#$&^_.+-]*");

    public FileDescription {
        fileName = Texts.required(fileName, "fileName", 255);
        if (fileName.indexOf('/') >= 0 || fileName.indexOf('\\') >= 0
                || fileName.equals(".") || fileName.equals("..")
                || fileName.chars().anyMatch(Character::isISOControl)) {
            throw new InvalidValueException("fileName", "must be a plain file name without a path");
        }
        contentType = mediaType(contentType);
    }

    /** Drops parameters such as a charset; falls back to plain binary data. */
    private static String mediaType(String header) {
        if (header == null || header.isBlank()) {
            return DEFAULT_TYPE;
        }
        String type = header.split(";", 2)[0].strip().toLowerCase(Locale.ROOT);
        if (type.length() > 150 || !MEDIA_TYPE.matcher(type).matches()) {
            throw new InvalidValueException("Content-Type", "is not a valid media type");
        }
        return type;
    }
}
