package com.inventory.scanner.datamatrix;

/** Arithmetic in GF(256) with the Data Matrix polynomial x^8 + x^5 + x^3 + x^2 + 1. */
final class GaloisField {

    private static final int POLYNOMIAL = 0x12D;
    private static final int[] EXP = new int[255];
    private static final int[] LOG = new int[256];

    static {
        int value = 1;
        for (int power = 0; power < 255; power++) {
            EXP[power] = value;
            LOG[value] = power;
            value <<= 1;
            if (value >= 256) {
                value ^= POLYNOMIAL;
            }
        }
    }

    private GaloisField() {
    }

    /** alpha raised to {@code power}; negative powers are allowed. */
    static int exp(int power) {
        return EXP[Math.floorMod(power, 255)];
    }

    static int multiply(int a, int b) {
        return a == 0 || b == 0 ? 0 : EXP[(LOG[a] + LOG[b]) % 255];
    }

    static int divide(int a, int b) {
        if (b == 0) {
            throw new ArithmeticException("Division by zero in GF(256)");
        }
        return a == 0 ? 0 : EXP[(LOG[a] - LOG[b] + 255) % 255];
    }
}
