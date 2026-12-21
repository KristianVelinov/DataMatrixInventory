package com.inventory.scanner.scan;

import com.inventory.common.auth.Credentials;
import com.inventory.common.client.ServiceUnavailableException;
import com.inventory.scanner.datamatrix.DataMatrixDecoder;
import com.inventory.scanner.datamatrix.DecodedSymbol;
import com.inventory.scanner.datamatrix.DecodingException;
import com.inventory.scanner.frame.BitFrame;
import com.inventory.scanner.sticker.LabelIds;
import java.util.Optional;

/** The scan flow: raw bits, module grid, decoded ID, inventory record. */
public final class ScanService {

    private final DataMatrixDecoder decoder;
    private final InventoryLookup inventory;

    public ScanService(DataMatrixDecoder decoder, InventoryLookup inventory) {
        this.decoder = decoder;
        this.inventory = inventory;
    }

    /** @param caller whose records the ID is looked up in */
    public ScanResult process(Credentials caller, ScanSource.Scan scan) {
        DecodedSymbol symbol = decoder.decode(BitFrame.parse(scan.data()));
        String id = symbol.text();
        if (!LabelIds.isValid(id)) {
            throw new DecodingException("The symbol does not contain an inventory ID");
        }
        ScanResult.Status status;
        Object record = null;
        try {
            Optional<Object> found = inventory.find(caller, id);
            status = found.isPresent() ? ScanResult.Status.FOUND : ScanResult.Status.UNKNOWN_ID;
            record = found.orElse(null);
        } catch (ServiceUnavailableException e) {
            status = ScanResult.Status.INVENTORY_UNAVAILABLE;
        }
        return new ScanResult(
                scan.position(), id, symbol.correctedCodewords(), symbol.rotation(), status, record);
    }
}
