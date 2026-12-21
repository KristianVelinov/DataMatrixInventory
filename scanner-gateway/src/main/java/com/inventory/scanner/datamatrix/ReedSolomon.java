package com.inventory.scanner.datamatrix;

import java.util.Arrays;

/**
 * Reed-Solomon code as used by ECC 200: generator roots alpha^1 to alpha^n. In a codeword
 * array the first element is the highest-order coefficient; the helper polynomials of the
 * decoder are stored lowest order first.
 */
final class ReedSolomon {

    /** A corrected codeword array and the number of codewords that had to be changed. */
    record Correction(int[] codewords, int corrected) {
    }

    private final int checkCount;
    private final int[] generator;

    ReedSolomon(int checkCount) {
        this.checkCount = checkCount;
        int[] product = {1}; // highest order first
        for (int root = 1; root <= checkCount; root++) {
            int[] next = Arrays.copyOf(product, product.length + 1);
            for (int i = 0; i < product.length; i++) {
                next[i + 1] ^= GaloisField.multiply(product[i], GaloisField.exp(root));
            }
            product = next;
        }
        this.generator = product;
    }

    /** Returns the data followed by its check codewords. */
    int[] encode(int[] data) {
        int[] remainder = new int[checkCount];
        for (int value : data) {
            int factor = value ^ remainder[0];
            System.arraycopy(remainder, 1, remainder, 0, checkCount - 1);
            remainder[checkCount - 1] = 0;
            for (int i = 0; i < checkCount; i++) {
                remainder[i] ^= GaloisField.multiply(factor, generator[i + 1]);
            }
        }
        int[] result = Arrays.copyOf(data, data.length + checkCount);
        System.arraycopy(remainder, 0, result, data.length, checkCount);
        return result;
    }

    /**
     * Repairs up to {@code checkCount / 2} wrong codewords.
     *
     * @throws DecodingException if there is more damage than that
     */
    Correction correct(int[] received) {
        int[] syndromes = syndromes(received);
        if (allZero(syndromes)) {
            return new Correction(received.clone(), 0);
        }
        int[] locator = errorLocator(syndromes);
        int errors = degree(locator);
        if (errors * 2 > checkCount) {
            throw tooDamaged();
        }
        // evaluator(x) = syndromes(x) * locator(x) mod x^checkCount
        int[] evaluator = new int[checkCount];
        for (int i = 0; i < checkCount; i++) {
            for (int j = 0; j <= i && j < locator.length; j++) {
                evaluator[i] ^= GaloisField.multiply(syndromes[i - j], locator[j]);
            }
        }
        int[] repaired = received.clone();
        int found = 0;
        for (int position = 0; position < repaired.length; position++) {
            int inverse = GaloisField.exp(-(repaired.length - 1 - position));
            if (evaluate(locator, inverse) != 0) {
                continue;
            }
            int[] derivative = new int[locator.length];
            for (int i = 1; i < locator.length; i += 2) {
                derivative[i - 1] = locator[i];
            }
            int slope = evaluate(derivative, inverse);
            if (slope == 0) {
                throw tooDamaged();
            }
            repaired[position] ^= GaloisField.divide(evaluate(evaluator, inverse), slope);
            found++;
        }
        if (found != errors || !allZero(syndromes(repaired))) {
            throw tooDamaged();
        }
        return new Correction(repaired, found);
    }

    private int[] syndromes(int[] codewords) {
        int[] result = new int[checkCount];
        for (int i = 0; i < checkCount; i++) {
            int x = GaloisField.exp(i + 1);
            int sum = 0;
            for (int value : codewords) {
                sum = GaloisField.multiply(sum, x) ^ value;
            }
            result[i] = sum;
        }
        return result;
    }

    /** Berlekamp-Massey: the shortest recurrence that generates the syndromes. */
    private int[] errorLocator(int[] syndromes) {
        int[] current = new int[checkCount + 1];
        int[] previous = new int[checkCount + 1];
        current[0] = 1;
        previous[0] = 1;
        int length = 0;
        int shift = 1;
        int previousDiscrepancy = 1;
        for (int n = 0; n < checkCount; n++) {
            int discrepancy = syndromes[n];
            for (int i = 1; i <= length; i++) {
                discrepancy ^= GaloisField.multiply(current[i], syndromes[n - i]);
            }
            if (discrepancy == 0) {
                shift++;
                continue;
            }
            int[] before = current.clone();
            int factor = GaloisField.divide(discrepancy, previousDiscrepancy);
            for (int i = 0; i + shift <= checkCount; i++) {
                current[i + shift] ^= GaloisField.multiply(factor, previous[i]);
            }
            if (2 * length <= n) {
                length = n + 1 - length;
                previous = before;
                previousDiscrepancy = discrepancy;
                shift = 1;
            } else {
                shift++;
            }
        }
        if (degree(current) != length) {
            throw tooDamaged();
        }
        return Arrays.copyOf(current, length + 1);
    }

    private static int evaluate(int[] lowestFirst, int x) {
        int sum = 0;
        for (int i = lowestFirst.length - 1; i >= 0; i--) {
            sum = GaloisField.multiply(sum, x) ^ lowestFirst[i];
        }
        return sum;
    }

    private static int degree(int[] lowestFirst) {
        for (int i = lowestFirst.length - 1; i > 0; i--) {
            if (lowestFirst[i] != 0) {
                return i;
            }
        }
        return 0;
    }

    private static boolean allZero(int[] values) {
        return Arrays.stream(values).allMatch(value -> value == 0);
    }

    private static DecodingException tooDamaged() {
        return new DecodingException("The symbol is too damaged to correct");
    }
}
