package com.inventory.desktop.ui;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.AccessDeniedException;
import java.nio.file.NoSuchFileException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** How values are shown. */
public final class Format {

    private static final DateTimeFormatter MOMENT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private Format() {
    }

    public static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    /** For a detail view, where an empty line would be confusing. */
    public static String orDash(Object value) {
        return value == null || value.toString().isBlank() ? "—" : value.toString();
    }

    public static String moment(Instant instant) {
        return instant == null ? "" : MOMENT.format(instant);
    }

    public static String money(BigDecimal amount) {
        return amount == null ? "" : amount.toPlainString();
    }

    public static String size(Long bytes) {
        if (bytes == null) {
            return "";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double value = bytes / 1024.0;
        String unit = "KB";
        if (value >= 1024) {
            value /= 1024;
            unit = "MB";
        }
        if (value >= 1024) {
            value /= 1024;
            unit = "GB";
        }
        return String.format(Locale.ROOT, "%.1f %s", value, unit);
    }

    /** {@code SPECIFICATION} becomes {@code Specification}. */
    public static String word(Object constant) {
        String value = text(constant);
        return value.isEmpty()
                ? value
                : value.charAt(0) + value.substring(1).toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    public static String message(Throwable error) {
        if (error instanceof NoSuchFileException missing) {
            return "There is no such file or folder: " + missing.getFile();
        }
        if (error instanceof AccessDeniedException denied) {
            return "Access to this file was denied: " + denied.getFile();
        }
        String message = error.getMessage();
        if (message == null || message.isBlank()) {
            return error instanceof IOException
                    ? "Reading or writing a file failed"
                    : "Something went wrong (" + error.getClass().getSimpleName() + ")";
        }
        return message;
    }
}
