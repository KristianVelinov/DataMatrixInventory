package com.inventory.scanner.scan;

/**
 * Where raw scan data comes from. Today a file stands in for the hardware; a USB serial scanner
 * would be another implementation returning the same bit text.
 */
public interface ScanSource {

    /** The raw data of the next scan. */
    Scan next();

    /**
     * @param position where the data came from, if the source numbers its scans
     * @param data     bit text as described by {@code BitFrame}
     */
    record Scan(Integer position, String data) {
    }
}
