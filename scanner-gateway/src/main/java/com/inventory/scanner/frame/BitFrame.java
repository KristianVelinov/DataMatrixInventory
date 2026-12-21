package com.inventory.scanner.frame;

import com.inventory.scanner.datamatrix.DecodingException;
import com.inventory.scanner.datamatrix.SymbolMatrix;
import com.inventory.scanner.datamatrix.Symbology;
import java.util.List;

/**
 * The raw data of one scan as text: {@code 1} for a dark module, {@code 0} for a light one,
 * row by row from the top. Either 144 modules (full symbol) or 100 (data region only), as one
 * line or one line per row.
 */
public final class BitFrame {

    private BitFrame() {
    }

    /** Checks structure and size and builds the module grid. */
    public static SymbolMatrix parse(String raw) {
        List<String> lines = raw.lines()
                .map(line -> line.replace("\uFEFF", "").replaceAll("\\s", ""))
                .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                .toList();
        if (lines.stream().anyMatch(line -> !line.matches("[01]+"))) {
            throw new DecodingException("Scan data may contain only the characters 0 and 1");
        }
        int size = sizeOf(lines);
        String bits = String.join("", lines);
        boolean[] modules = new boolean[bits.length()];
        for (int i = 0; i < modules.length; i++) {
            modules[i] = bits.charAt(i) == '1';
        }
        return new SymbolMatrix(size, modules);
    }

    /** Whether a line on its own holds a whole symbol. */
    public static boolean isWholeSymbol(String line) {
        int length = line.replaceAll("\\s", "").length();
        return length == square(Symbology.SYMBOL_SIZE) || length == square(Symbology.DATA_SIZE);
    }

    private static int sizeOf(List<String> lines) {
        for (int size : new int[] {Symbology.SYMBOL_SIZE, Symbology.DATA_SIZE}) {
            boolean oneLine = lines.size() == 1 && lines.get(0).length() == square(size);
            boolean rows = lines.size() == size && lines.stream().allMatch(line -> line.length() == size);
            if (oneLine || rows) {
                return size;
            }
        }
        throw new DecodingException(
                "Scan data must be 12 rows of 12 modules or 10 rows of 10 (or the same on one line)");
    }

    private static int square(int side) {
        return side * side;
    }
}
