package com.inventory.identity.domain;

import com.inventory.common.error.InvalidValueException;
import java.util.Locale;
import java.util.regex.Pattern;

/** The code a group's owner gives to people who should join, e.g. {@code K7QM-2XRT-9HBD}. */
public record InviteCode(String value) {

    private static final Pattern CHARACTERS = Pattern.compile("[A-Z0-9]{12}");

    /** Accepts any letter case, with or without dashes and spaces. */
    public InviteCode {
        String plain = value == null ? "" : value.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        if (!CHARACTERS.matcher(plain).matches()) {
            throw new InvalidValueException("inviteCode", "must be 12 letters and digits");
        }
        value = plain.substring(0, 4) + "-" + plain.substring(4, 8) + "-" + plain.substring(8);
    }
}
