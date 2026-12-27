package com.inventory.scanner.scan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.inventory.common.auth.Credentials;
import com.inventory.common.auth.GroupId;
import com.inventory.common.client.ServiceUnavailableException;
import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;
import com.inventory.scanner.datamatrix.DataMatrixDecoder;
import com.inventory.scanner.datamatrix.DataMatrixEncoder;
import com.inventory.scanner.datamatrix.DecodingException;
import com.inventory.scanner.sticker.RawSticker;
import com.inventory.scanner.sticker.StickerStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ScanServiceTest {

    private static final Credentials CALLER = new Credentials("token", new GroupId(new UUID(0, 1)));

    private final DataMatrixEncoder encoder = new DataMatrixEncoder();

    @Test
    void passesTheDecodedIdToTheInventory() {
        ScanResult result = service((caller, id) -> Optional.of("record of " + id)).process(CALLER, scan("A0000001"));

        assertEquals(ScanResult.Status.FOUND, result.status());
        assertEquals("A0000001", result.id());
        assertEquals("record of A0000001", result.record());
    }

    @Test
    void saysWhenTheIdIsUnknownOrTheInventoryIsDown() {
        ScanResult unknown = service((caller, id) -> Optional.empty()).process(CALLER, scan("A0000001"));
        ScanResult down = service((caller, id) -> {
            throw new ServiceUnavailableException("inventory API", "down", null);
        }).process(CALLER, scan("A0000001"));

        assertEquals(ScanResult.Status.UNKNOWN_ID, unknown.status());
        assertEquals(ScanResult.Status.INVENTORY_UNAVAILABLE, down.status());
        assertEquals("A0000001", down.id());
        assertNull(down.record());
    }

    @Test
    void doesNotAskAboutSymbolsThatAreNoInventoryId() {
        ScanService service = service((caller, id) -> {
            throw new AssertionError("must not be asked");
        });

        assertThrows(DecodingException.class, () -> service.process(CALLER, scan("HELLO")));
    }

    @Test
    void theEmulatedScannerWorksThroughTheRollAndStartsOver() {
        List<RawSticker> roll = new ArrayList<>();
        EmulatedScanner scanner = new EmulatedScanner(new StickerStore() {
            @Override
            public List<RawSticker> readAll() {
                return roll;
            }

            @Override
            public void writeAll(List<RawSticker> stickers) {
                throw new AssertionError("a scanner only reads");
            }
        });
        assertThrows(DomainException.class, scanner::next);

        roll.add(new RawSticker(List.of(), List.of("first")));
        roll.add(new RawSticker(List.of(), List.of("second")));

        assertEquals(List.of(1, 2, 1), List.of(
                scanner.next().position(), scanner.next().position(), scanner.next().position()));
        assertEquals("second", scanner.at(2).data());
        assertEquals(1, scanner.next().position());
        assertThrows(DomainException.class, () -> scanner.at(3));
        assertThrows(DomainException.class, () -> scanner.at(0));
    }

    @Test
    void aScannerThatCannotNumberItsScansRefusesToPickAPosition() {
        ScanSource fixedScanner = () -> new ScanSource.Scan(null, "bits");

        DomainException refusal = assertThrows(DomainException.class, () -> fixedScanner.at(1));

        assertEquals(ErrorType.INVALID, refusal.type());
        assertEquals("bits", fixedScanner.next().data());
    }

    private static ScanService service(InventoryLookup lookup) {
        return new ScanService(new DataMatrixDecoder(), lookup);
    }

    private ScanSource.Scan scan(String text) {
        return new ScanSource.Scan(null, String.join("\n", encoder.encode(text).rows()));
    }
}
