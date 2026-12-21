package com.inventory.scanner.datamatrix;

/**
 * The border of an upright symbol: solid left and bottom edges (the "L"), and alternating
 * modules along the top and right edges.
 */
final class FinderPattern {

    private static final int LAST = Symbology.SYMBOL_SIZE - 1;

    private FinderPattern() {
    }

    static boolean isBorder(int row, int column) {
        return row == 0 || column == 0 || row == LAST || column == LAST;
    }

    static boolean isDark(int row, int column) {
        if (column == 0 || row == LAST) {
            return true;
        }
        return row == 0 ? column % 2 == 0 : row % 2 == 1;
    }

    /** Number of border modules of a full symbol that differ from the pattern. */
    static int mismatches(SymbolMatrix symbol) {
        int count = 0;
        for (int row = 0; row <= LAST; row++) {
            for (int column = 0; column <= LAST; column++) {
                if (isBorder(row, column) && symbol.isDark(row, column) != isDark(row, column)) {
                    count++;
                }
            }
        }
        return count;
    }
}
