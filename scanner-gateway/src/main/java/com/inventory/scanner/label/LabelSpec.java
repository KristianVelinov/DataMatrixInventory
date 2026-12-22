package com.inventory.scanner.label;

import com.inventory.common.error.InvalidValueException;

/**
 * @param moduleMm printed width of one module in millimetres
 * @param caption  print the ID as text under the symbol (vector formats)
 */
public record LabelSpec(double moduleMm, boolean caption) {

    public static final double DEFAULT_MODULE_MM = 1.0;

    public LabelSpec {
        // Written so that NaN is rejected too.
        if (!(moduleMm >= 0.25 && moduleMm <= 10)) {
            throw new InvalidValueException("moduleMm", "must be between 0.25 and 10");
        }
    }
}
