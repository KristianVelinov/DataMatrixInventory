package com.inventory.scanner.label;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Label geometry in module units, shared by the renderers. */
final class LabelLayout {

    /** Blank margin around the symbol. ECC 200 requires at least one module. */
    static final int QUIET_ZONE = 2;
    static final double CAPTION_SIZE = 2.4;
    /** Distance from the top of the label to the text baseline. */
    static final double CAPTION_BASELINE = 17.2;
    static final int CAPTION_HEIGHT = 2;

    private LabelLayout() {
    }

    static int width(int symbolSize) {
        return symbolSize + 2 * QUIET_ZONE;
    }

    static int height(int symbolSize, boolean caption) {
        return width(symbolSize) + (caption ? CAPTION_HEIGHT : 0);
    }

    /** A number with a decimal point whatever the computer's language settings are. */
    static String number(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
