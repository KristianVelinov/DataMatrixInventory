package com.inventory.scanner.datamatrix;

/** Builds the 12x12 ECC 200 symbol for a short ASCII text. Stateless and thread-safe. */
public final class DataMatrixEncoder {

    private final ReedSolomon reedSolomon = new ReedSolomon(Symbology.ERROR_CODEWORDS);

    public SymbolMatrix encode(String text) {
        int[] codewords = reedSolomon.encode(AsciiEncodation.encode(text, Symbology.DATA_CODEWORDS));
        int size = Symbology.SYMBOL_SIZE;
        boolean[] modules = new boolean[size * size];
        for (int row = 0; row < size; row++) {
            for (int column = 0; column < size; column++) {
                modules[row * size + column] = FinderPattern.isBorder(row, column)
                        ? FinderPattern.isDark(row, column)
                        : dataModule(codewords, row - 1, column - 1);
            }
        }
        return new SymbolMatrix(size, modules);
    }

    private static boolean dataModule(int[] codewords, int row, int column) {
        int place = ModulePlacement.at(row, column);
        if (place < 0) {
            return place == ModulePlacement.FIXED_DARK;
        }
        return (codewords[place / 8] & (0x80 >> (place % 8))) != 0;
    }
}
