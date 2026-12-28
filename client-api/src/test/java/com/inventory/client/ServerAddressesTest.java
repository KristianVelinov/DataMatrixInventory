package com.inventory.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ServerAddressesTest {

    private static ServerAddresses withInventory(String address) {
        return new ServerAddresses(address, "http://scanner", "http://documents");
    }

    @Test
    void addsHttpWhenTheSchemeIsMissing() {
        assertEquals("http://localhost:8080", withInventory("localhost:8080").inventory());
    }

    @Test
    void removesSpacesAndTrailingSlashes() {
        assertEquals("http://host:1", withInventory("  http://host:1///  ").inventory());
    }

    @Test
    void keepsHttps() {
        assertEquals("https://host", withInventory("https://host").inventory());
    }

    @Test
    void theLocalDefaultsAreValidAddresses() {
        assertEquals("http://127.0.0.1:8081", ServerAddresses.LOCAL.scanner());
    }

    @Test
    void rejectsAMissingAddress() {
        assertThrows(IllegalArgumentException.class, () -> withInventory(null));
        assertThrows(IllegalArgumentException.class, () -> withInventory("   "));
    }

    @Test
    void rejectsSchemesOtherThanHttpAndHttps() {
        assertThrows(IllegalArgumentException.class, () -> withInventory("ftp://host"));
    }

    @Test
    void rejectsAnAddressThatIsNotAWebAddress() {
        IllegalArgumentException refusal =
                assertThrows(IllegalArgumentException.class, () -> withInventory("http://bad host"));

        assertTrue(refusal.getMessage().contains("bad host"), refusal.getMessage());
    }

    @Test
    void namesTheServiceWhoseAddressIsWrong() {
        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                () -> new ServerAddresses("http://inventory", "nope://scanner", "http://documents"));

        assertTrue(refusal.getMessage().contains("scanner gateway"), refusal.getMessage());
    }
}
