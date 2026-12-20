package com.inventory.api.item.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.inventory.api.box.BoxId;
import com.inventory.common.error.InvalidValueException;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ItemDetailsTest {

    @Test
    void normalisesOptionalFields() {
        ItemDetails details = new ItemDetails(
                " Резистор ", " ", null, "", 5, null, purchase("1.5"), null);

        assertEquals("Резистор", details.title());
        assertNull(details.description());
        assertNull(details.manufacturer());
        assertEquals(new BigDecimal("1.50"), details.purchase().price());
        assertEquals(Placement.unknown(), details.placement());
    }

    @Test
    void enforcesRequiredFields() {
        assertInvalid("title", () -> new ItemDetails(" ", null, null, null, 1, null, purchase("0"), null));
        assertInvalid("quantity", () -> new ItemDetails("x", null, null, null, 0, null, purchase("0"), null));
        assertInvalid("purchase", () -> new ItemDetails("x", null, null, null, 1, null, null, null));
    }

    @Test
    void checksPrices() {
        assertInvalid("purchase.price", () -> purchase(null));
        assertInvalid("purchase.price", () -> purchase("-0.01"));
        assertInvalid("purchase.price", () -> purchase("0.001"));
        assertInvalid("purchase.price", () -> purchase("10000000000"));
        assertInvalid("purchase.price", () -> purchase("1e999999999"));
        assertEquals(new BigDecimal("9999999999.99"), purchase("9999999999.99").price());
        assertEquals(new BigDecimal("2.10"), purchase("2.1000").price());
    }

    @Test
    void acceptsOnlyWebAddresses() {
        for (String url : new String[] {"ftp://host/x", "javascript:alert(1)", "example.com", "http://", "http://a b"}) {
            assertInvalid("purchase.url", () -> new Purchase(null, BigDecimal.ZERO, null, url));
        }
        assertEquals("HTTPS://shop.example/p?id=1",
                new Purchase(null, BigDecimal.ZERO, null, "HTTPS://shop.example/p?id=1").url());
    }

    @Test
    void aBoxedItemCannotHaveItsOwnLocation() {
        assertInvalid("placement.location", () -> new Placement(new BoxId("B0000001"), "shelf"));
    }

    @Test
    void checksIdentifierFormats() {
        for (String bad : new String[] {null, "", "A1", "a0000001", "B0000001", "A00000001"}) {
            assertInvalid("id", () -> new ItemId(bad));
        }
        assertInvalid("boxId", () -> new BoxId("A0000001"));
    }

    @Test
    void archivingTwiceKeepsTheFirstTime() {
        Instant first = Instant.parse("2026-01-01T00:00:00Z");
        Item item = new Item(new ItemId("A0000001"),
                new ItemDetails("x", null, null, null, 1, null, purchase("0"), null), null, first, first, 0);

        Item archived = item.archived(first).archived(first.plusSeconds(60));

        assertEquals(first, archived.archivedAt());
        assertEquals(item, archived.restored());
    }

    private static Purchase purchase(String price) {
        return new Purchase(null, price == null ? null : new BigDecimal(price), null, null);
    }

    private static void assertInvalid(String field, Runnable action) {
        assertEquals(field, assertThrows(InvalidValueException.class, action::run).field());
    }
}
