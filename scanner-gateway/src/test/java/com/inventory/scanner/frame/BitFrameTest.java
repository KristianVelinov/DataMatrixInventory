package com.inventory.scanner.frame;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.inventory.scanner.datamatrix.DecodingException;
import com.inventory.scanner.datamatrix.SymbolMatrix;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class BitFrameTest {

    @Test
    void acceptsRowsOrOneLineInBothSizes() {
        for (int size : new int[] {12, 10}) {
            String row = "10".repeat(size / 2);
            String rows = String.join("\r\n", Collections.nCopies(size, row));
            SymbolMatrix fromRows = BitFrame.parse(rows);
            assertEquals(size, fromRows.size());
            assertEquals(fromRows, BitFrame.parse(row.repeat(size)));
            assertEquals(Collections.nCopies(size, row), fromRows.rows());
        }
    }

    @Test
    void ignoresCommentsSpacingAndAByteOrderMark() {
        String rows = "\uFEFF# A0000001\n\n" + "1 0 1 0 1 0 1 0 1 0\n".repeat(10);
        assertEquals(10, BitFrame.parse(rows).size());
    }

    @Test
    void rejectsWrongSizesAndCharacters() {
        for (String bad : List.of(
                "", "0101", "0".repeat(143), "0".repeat(145),
                "000000000000\n".repeat(11), "0000000000\n".repeat(9) + "00000000000",
                "0".repeat(143) + "x")) {
            assertThrows(DecodingException.class, () -> BitFrame.parse(bad), bad);
        }
    }
}
