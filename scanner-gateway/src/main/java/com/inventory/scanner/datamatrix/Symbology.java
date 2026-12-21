package com.inventory.scanner.datamatrix;

/**
 * Fixed properties of the one supported symbol, ECC 200 size 12x12. It holds an ID such as
 * {@code A0000001} exactly: one codeword for the letter and four for the seven digits.
 */
public final class Symbology {

    /** Modules per side including the finder pattern. */
    public static final int SYMBOL_SIZE = 12;
    /** Modules per side of the data region inside the finder pattern. */
    public static final int DATA_SIZE = 10;
    static final int DATA_CODEWORDS = 5;
    static final int ERROR_CODEWORDS = 7;
    static final int TOTAL_CODEWORDS = DATA_CODEWORDS + ERROR_CODEWORDS;

    private Symbology() {
    }
}
