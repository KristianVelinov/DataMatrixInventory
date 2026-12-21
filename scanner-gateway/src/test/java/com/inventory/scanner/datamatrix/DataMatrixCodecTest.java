package com.inventory.scanner.datamatrix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class DataMatrixCodecTest {

    private final DataMatrixEncoder encoder = new DataMatrixEncoder();
    private final DataMatrixDecoder decoder = new DataMatrixDecoder();

    /** Reference symbols produced by libdmtx, an independent ECC 200 implementation. */
    @Test
    void matchesSymbolsOfAnIndependentEncoder() {
        assertEquals(List.of(
                "101010101010", "110010000011", "100000010000", "101011010011",
                "101101001000", "100000000001", "111011011000", "101000000001",
                "111111101000", "110010010101", "100010001010", "111111111111"),
                encoder.encode("A0000001").rows());
        assertEquals(List.of(
                "101010101010", "110010000011", "100000110000", "101011001011",
                "100101111000", "110011001111", "111101100100", "101110011101",
                "110000101110", "110011001101", "100010101010", "111111111111"),
                encoder.encode("B0000042").rows());
    }

    @Test
    void readsBackWhatItWrites() {
        Random random = new Random(1);
        for (int i = 0; i < 2000; i++) {
            String id = (i % 2 == 0 ? "A" : "B") + "%07d".formatted(random.nextInt(10_000_000));
            DecodedSymbol decoded = decoder.decode(encoder.encode(id));
            assertEquals(id, decoded.text());
            assertEquals(0, decoded.correctedCodewords());
            assertEquals(0, decoded.rotation());
        }
    }

    @Test
    void readsASymbolInAnyOrientation() {
        SymbolMatrix symbol = encoder.encode("A1234567");
        for (int turns = 1; turns < 4; turns++) {
            symbol = symbol.rotatedClockwise();
            DecodedSymbol decoded = decoder.decode(symbol);
            assertEquals("A1234567", decoded.text());
            assertEquals(360 - 90 * turns, decoded.rotation());
        }
    }

    @Test
    void readsTheDataRegionAloneInAnyOrientation() {
        SymbolMatrix region = dataRegion(encoder.encode("B7654321"));
        for (int turns = 0; turns < 4; turns++) {
            assertEquals("B7654321", decoder.decode(region).text());
            region = region.rotatedClockwise();
        }
    }

    @Test
    void repairsUpToThreeDamagedCodewords() {
        SymbolMatrix symbol = encoder.encode("A0000123");
        Random random = new Random(2);
        for (int trial = 0; trial < 300; trial++) {
            int damaged = 1 + trial % 3;
            DecodedSymbol decoded = decoder.decode(damage(symbol, damaged, random));
            assertEquals("A0000123", decoded.text());
            assertEquals(damaged, decoded.correctedCodewords());
        }
    }

    @Test
    void rejectsASymbolThatIsDamagedBeyondRepair() {
        SymbolMatrix symbol = encoder.encode("A0000123");
        boolean[] modules = modules(symbol);
        // Blank out the whole data region but keep the finder pattern.
        for (int row = 1; row <= 10; row++) {
            for (int column = 1; column <= 10; column++) {
                modules[row * 12 + column] = false;
            }
        }
        modules[5 * 12 + 5] = true;
        assertThrows(DecodingException.class, () -> decoder.decode(new SymbolMatrix(12, modules)));
    }

    @Test
    void toleratesSomeDamageToTheFinderPatternButNotTooMuch() {
        boolean[] modules = modules(encoder.encode("A0000009"));
        for (int row = 0; row < 6; row++) {
            modules[row * 12] ^= true;
        }
        assertEquals("A0000009", decoder.decode(new SymbolMatrix(12, modules)).text());

        for (int row = 6; row < 12; row++) {
            modules[row * 12] ^= true;
        }
        assertThrows(DecodingException.class, () -> decoder.decode(new SymbolMatrix(12, modules)));
    }

    @Test
    void refusesTextThatDoesNotFit() {
        assertThrows(RuntimeException.class, () -> encoder.encode("ABCDEFGHIJ"));
    }

    /** Flips at least one module in each of {@code count} different codewords. */
    private static SymbolMatrix damage(SymbolMatrix symbol, int count, Random random) {
        List<Integer> codewords = new ArrayList<>(
                IntStream.range(0, Symbology.TOTAL_CODEWORDS).boxed().toList());
        Collections.shuffle(codewords, random);
        boolean[] modules = modules(symbol);
        for (int codeword : codewords.subList(0, count)) {
            int mask = 1 + random.nextInt(255);
            for (int row = 0; row < Symbology.DATA_SIZE; row++) {
                for (int column = 0; column < Symbology.DATA_SIZE; column++) {
                    int place = ModulePlacement.at(row, column);
                    if (place >= 0 && place / 8 == codeword && (mask & (0x80 >> (place % 8))) != 0) {
                        modules[(row + 1) * 12 + column + 1] ^= true;
                    }
                }
            }
        }
        return new SymbolMatrix(12, modules);
    }

    private static boolean[] modules(SymbolMatrix symbol) {
        boolean[] modules = new boolean[symbol.size() * symbol.size()];
        for (int row = 0; row < symbol.size(); row++) {
            for (int column = 0; column < symbol.size(); column++) {
                modules[row * symbol.size() + column] = symbol.isDark(row, column);
            }
        }
        return modules;
    }

    private static SymbolMatrix dataRegion(SymbolMatrix symbol) {
        boolean[] modules = new boolean[100];
        for (int row = 0; row < 10; row++) {
            for (int column = 0; column < 10; column++) {
                modules[row * 10 + column] = symbol.isDark(row + 1, column + 1);
            }
        }
        return new SymbolMatrix(10, modules);
    }
}
