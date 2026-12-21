package com.inventory.scanner.datamatrix;

/** ECC 200 ASCII encodation: one codeword per character, or per pair of digits. */
final class AsciiEncodation {

    private static final int PAD = 129;
    private static final int DIGIT_PAIRS = 130;
    private static final int LAST_DIGIT_PAIR = 229;

    private AsciiEncodation() {
    }

    static int[] encode(String text, int capacity) {
        int[] codewords = new int[capacity];
        int used = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int codeword;
            if (isDigit(c) && i + 1 < text.length() && isDigit(text.charAt(i + 1))) {
                codeword = DIGIT_PAIRS + (c - '0') * 10 + (text.charAt(++i) - '0');
            } else if (c < 128) {
                codeword = c + 1;
            } else {
                throw new IllegalArgumentException("Only ASCII text can be encoded: " + text);
            }
            if (used == capacity) {
                throw new IllegalArgumentException("Text does not fit in the symbol: " + text);
            }
            codewords[used++] = codeword;
        }
        if (used < capacity) {
            codewords[used++] = PAD;
        }
        while (used < capacity) {
            // Further pads are scrambled by their 1-based position (253-state algorithm).
            int pad = PAD + (149 * (used + 1)) % 253 + 1;
            codewords[used++] = pad > 254 ? pad - 254 : pad;
        }
        return codewords;
    }

    static String decode(int[] codewords) {
        StringBuilder text = new StringBuilder();
        for (int codeword : codewords) {
            if (codeword == PAD) {
                break;
            }
            if (codeword >= 1 && codeword <= 128) {
                text.append((char) (codeword - 1));
            } else if (codeword >= DIGIT_PAIRS && codeword <= LAST_DIGIT_PAIR) {
                int pair = codeword - DIGIT_PAIRS;
                text.append(pair / 10).append(pair % 10);
            } else {
                throw new DecodingException("The symbol uses an unsupported encodation (codeword " + codeword + ")");
            }
        }
        return text.toString();
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }
}
