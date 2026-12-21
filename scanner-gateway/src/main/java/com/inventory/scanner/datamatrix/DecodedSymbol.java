package com.inventory.scanner.datamatrix;

/**
 * @param text               the payload
 * @param correctedCodewords how many damaged codewords error correction repaired
 * @param rotation           degrees the input had to be turned clockwise to be upright
 */
public record DecodedSymbol(String text, int correctedCodewords, int rotation) {
}
