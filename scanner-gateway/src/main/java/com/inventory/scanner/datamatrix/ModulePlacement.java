package com.inventory.scanner.datamatrix;

/**
 * The module placement algorithm of ISO/IEC 16022 (annex F): which bit of which codeword
 * sits in each module of the data region. Computed once.
 */
final class ModulePlacement {

    /** Marks a module that carries no codeword bit and is always light. */
    static final int FIXED_LIGHT = -1;
    /** Marks a module that carries no codeword bit and is always dark. */
    static final int FIXED_DARK = -2;

    private static final int SIZE = Symbology.DATA_SIZE;
    private static final int[] MAP = new Builder(SIZE).build();

    private ModulePlacement() {
    }

    /**
     * For a data-region module: {@code codeword * 8 + bit} (bit 0 is the most significant),
     * or one of the fixed markers.
     */
    static int at(int row, int column) {
        return MAP[row * SIZE + column];
    }

    private static final class Builder {

        /** Modules per side of the data region; the rules differ between symbol sizes. */
        private final int size;
        private final int[] map;
        private final boolean[] taken;
        private int codeword;

        Builder(int size) {
            this.size = size;
            this.map = new int[size * size];
            this.taken = new boolean[size * size];
        }

        int[] build() {
            int row = 4;
            int column = 0;
            do {
                corners(row, column);
                // sweep up and to the right
                do {
                    if (row < size && column >= 0 && !taken[row * size + column]) {
                        utah(row, column);
                    }
                    row -= 2;
                    column += 2;
                } while (row >= 0 && column < size);
                row += 1;
                column += 3;
                // sweep down and to the left
                do {
                    if (row >= 0 && column < size && !taken[row * size + column]) {
                        utah(row, column);
                    }
                    row += 2;
                    column -= 2;
                } while (row < size && column >= 0);
                row += 3;
                column += 1;
            } while (row < size || column < size);

            for (int i = 0; i < map.length; i++) {
                if (!taken[i]) {
                    map[i] = FIXED_LIGHT;
                }
            }
            // The unused lower right corner gets a fixed diagonal.
            if (!taken[size * size - 1]) {
                map[size * size - 1] = FIXED_DARK;
                map[size * size - size - 2] = FIXED_DARK;
            }
            return map;
        }

        private void corners(int row, int column) {
            int last = size - 1;
            if (row == size && column == 0) {
                shape(new int[][] {{last, 0}, {last, 1}, {last, 2}, {0, last - 1}, {0, last},
                        {1, last}, {2, last}, {3, last}});
            }
            if (row == size - 2 && column == 0 && size % 4 != 0) {
                shape(new int[][] {{last - 2, 0}, {last - 1, 0}, {last, 0}, {0, last - 3}, {0, last - 2},
                        {0, last - 1}, {0, last}, {1, last}});
            }
            if (row == size - 2 && column == 0 && size % 8 == 4) {
                shape(new int[][] {{last - 2, 0}, {last - 1, 0}, {last, 0}, {0, last - 1}, {0, last},
                        {1, last}, {2, last}, {3, last}});
            }
            if (row == size + 4 && column == 2 && size % 8 == 0) {
                shape(new int[][] {{last, 0}, {last, last}, {0, last - 2}, {0, last - 1}, {0, last},
                        {1, last - 2}, {1, last - 1}, {1, last}});
            }
        }

        /** The standard L-shaped arrangement of the eight bits of a codeword. */
        private void utah(int row, int column) {
            shape(new int[][] {{row - 2, column - 2}, {row - 2, column - 1}, {row - 1, column - 2},
                    {row - 1, column - 1}, {row - 1, column}, {row, column - 2}, {row, column - 1}, {row, column}});
        }

        private void shape(int[][] positions) {
            for (int bit = 0; bit < 8; bit++) {
                int row = positions[bit][0];
                int column = positions[bit][1];
                // Modules outside the region wrap around to the opposite side.
                if (row < 0) {
                    row += size;
                    column += 4 - ((size + 4) % 8);
                }
                if (column < 0) {
                    column += size;
                    row += 4 - ((size + 4) % 8);
                }
                map[row * size + column] = codeword * 8 + bit;
                taken[row * size + column] = true;
            }
            codeword++;
        }
    }
}
