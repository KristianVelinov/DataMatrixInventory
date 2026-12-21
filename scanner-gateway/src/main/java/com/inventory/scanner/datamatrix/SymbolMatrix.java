package com.inventory.scanner.datamatrix;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** An immutable square grid of modules; {@code true} is dark. Row 0 is the top row. */
public final class SymbolMatrix {

    private final int size;
    private final boolean[] modules;

    public SymbolMatrix(int size, boolean[] modules) {
        if (modules.length != size * size) {
            throw new IllegalArgumentException("Expected " + size * size + " modules, got " + modules.length);
        }
        this.size = size;
        this.modules = modules.clone();
    }

    public int size() {
        return size;
    }

    public boolean isDark(int row, int column) {
        return modules[row * size + column];
    }

    /** The rows as text, {@code 1} for a dark module. */
    public List<String> rows() {
        List<String> rows = new ArrayList<>(size);
        for (int row = 0; row < size; row++) {
            StringBuilder text = new StringBuilder(size);
            for (int column = 0; column < size; column++) {
                text.append(isDark(row, column) ? '1' : '0');
            }
            rows.add(text.toString());
        }
        return rows;
    }

    public SymbolMatrix rotatedClockwise() {
        boolean[] rotated = new boolean[modules.length];
        for (int row = 0; row < size; row++) {
            for (int column = 0; column < size; column++) {
                rotated[column * size + (size - 1 - row)] = isDark(row, column);
            }
        }
        return new SymbolMatrix(size, rotated);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof SymbolMatrix matrix && size == matrix.size && Arrays.equals(modules, matrix.modules);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(modules);
    }

    @Override
    public String toString() {
        return String.join("\n", rows());
    }
}
