package com.inventory.identity.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.inventory.common.error.InvalidValueException;
import org.junit.jupiter.api.Test;

class AccountRulesTest {

    @Test
    void usernamesIgnoreCase() {
        assertEquals(new Username("ivan.petrov"), new Username("  Ivan.Petrov "));
        for (String bad : new String[] {null, "", "ab", "-abc", "has space", "иван", "x".repeat(33)}) {
            assertThrows(InvalidValueException.class, () -> new Username(bad), String.valueOf(bad));
        }
    }

    @Test
    void passwordsNeedLengthAndMustNotRepeatTheName() {
        Username name = new Username("ivanpetrov");

        Password.forAccount("осем зна", name, "password");
        Password.forAccount("x".repeat(128), name, "password");
        for (String bad : new String[] {null, "1234567", "        ", "x".repeat(129), "IvanPetrov"}) {
            InvalidValueException refused = assertThrows(InvalidValueException.class,
                    () -> Password.forAccount(bad, name, "newPassword"), String.valueOf(bad));
            assertEquals("newPassword", refused.field());
        }
        assertEquals("Password[hidden]", new Password("secret-secret").toString());
    }

    @Test
    void inviteCodesAreForgivingToType() {
        assertEquals("K7QM-2XRT-9HBD", new InviteCode(" k7qm2xrt 9hbd").value());
        assertThrows(InvalidValueException.class, () -> new InviteCode("K7QM-2XRT"));
        assertThrows(InvalidValueException.class, () -> new InviteCode(null));
    }
}
