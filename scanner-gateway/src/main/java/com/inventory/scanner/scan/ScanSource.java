package com.inventory.scanner.scan;

import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;

/**
 * Where raw scan data comes from. Today a file stands in for the hardware; a USB serial scanner
 * would be another implementation returning the same bit text.
 */
public interface ScanSource {

    /** The raw data of the next scan. */
    Scan next();

    /**
     * The raw data of the scan at a 1-based position, for sources that number their scans, such
     * as the sticker file. A source that cannot do this keeps this refusal.
     */
    default Scan at(int position) {
        throw new DomainException(ErrorType.INVALID, "This scanner cannot scan a chosen position");
    }

    /**
     * @param position where the data came from, if the source numbers its scans
     * @param data     bit text as described by {@code BitFrame}
     */
    record Scan(Integer position, String data) {
    }
}
