package com.inventory.scanner.sticker;

import com.inventory.common.error.InvalidValueException;
import java.util.regex.Pattern;

/** The text printed on stickers: A (item) or B (box) followed by seven digits. */
public final class LabelIds {

    private static final Pattern FORMAT = Pattern.compile("[AB][0-9]{7}");

    private LabelIds() {
    }

    public static boolean isValid(String id) {
        return id != null && FORMAT.matcher(id).matches();
    }

    public static String require(String id) {
        if (!isValid(id)) {
            throw new InvalidValueException("id", "must be A or B followed by 7 digits");
        }
        return id;
    }
}
