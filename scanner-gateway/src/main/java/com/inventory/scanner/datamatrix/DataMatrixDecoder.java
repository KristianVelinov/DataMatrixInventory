package com.inventory.scanner.datamatrix;

/**
 * Recovers the text from a module grid: either a full 12x12 symbol, or only its 10x10 data
 * region. Accepts any of the four rotations. Stateless and thread-safe.
 */
public final class DataMatrixDecoder {

    /**
     * Most border modules (of 44) that may be wrong. A correctly built symbol turned the wrong
     * way differs in far more.
     */
    private static final int MAX_BORDER_ERRORS = 6;

    private final ReedSolomon reedSolomon = new ReedSolomon(Symbology.ERROR_CODEWORDS);

    public DecodedSymbol decode(SymbolMatrix matrix) {
        return switch (matrix.size()) {
            case Symbology.SYMBOL_SIZE -> decodeFullSymbol(matrix);
            case Symbology.DATA_SIZE -> decodeDataRegion(matrix);
            default -> throw new DecodingException("Expected a 12x12 symbol or a 10x10 data region");
        };
    }

    /** The finder pattern shows which way up the symbol is. */
    private DecodedSymbol decodeFullSymbol(SymbolMatrix matrix) {
        SymbolMatrix upright = null;
        int bestRotation = 0;
        int fewest = Integer.MAX_VALUE;
        SymbolMatrix turned = matrix;
        for (int rotation = 0; rotation < 360; rotation += 90) {
            int mismatches = FinderPattern.mismatches(turned);
            if (mismatches < fewest) {
                fewest = mismatches;
                upright = turned;
                bestRotation = rotation;
            }
            turned = turned.rotatedClockwise();
        }
        if (fewest > MAX_BORDER_ERRORS) {
            throw new DecodingException("No Data Matrix finder pattern found");
        }
        return read(upright, 1, bestRotation);
    }

    /** Without a finder pattern, try each rotation until error correction succeeds. */
    private DecodedSymbol decodeDataRegion(SymbolMatrix matrix) {
        DecodingException uprightFailure = null;
        SymbolMatrix turned = matrix;
        for (int rotation = 0; rotation < 360; rotation += 90) {
            try {
                return read(turned, 0, rotation);
            } catch (DecodingException e) {
                if (uprightFailure == null) {
                    uprightFailure = e;
                }
            }
            turned = turned.rotatedClockwise();
        }
        throw uprightFailure;
    }

    /** @param border width of the border around the data region in this matrix */
    private DecodedSymbol read(SymbolMatrix upright, int border, int rotation) {
        int[] codewords = new int[Symbology.TOTAL_CODEWORDS];
        for (int row = 0; row < Symbology.DATA_SIZE; row++) {
            for (int column = 0; column < Symbology.DATA_SIZE; column++) {
                int place = ModulePlacement.at(row, column);
                if (place >= 0 && upright.isDark(row + border, column + border)) {
                    codewords[place / 8] |= 0x80 >> (place % 8);
                }
            }
        }
        ReedSolomon.Correction correction = reedSolomon.correct(codewords);
        int[] data = new int[Symbology.DATA_CODEWORDS];
        System.arraycopy(correction.codewords(), 0, data, 0, data.length);
        return new DecodedSymbol(AsciiEncodation.decode(data), correction.corrected(), rotation);
    }
}
