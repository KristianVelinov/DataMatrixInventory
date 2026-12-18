package com.inventory.common.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.inventory.common.error.InvalidValueException;
import org.junit.jupiter.api.Test;

class TextsTest {

    @Test
    void trimsAndTurnsBlankIntoNull() {
        assertEquals("a b", Texts.optional("  a b \n", "f", 10));
        assertNull(Texts.optional("   ", "f", 10));
        assertNull(Texts.optional(null, "f", 10));
    }

    @Test
    void countsCharactersLikePostgres() {
        // two characters, four UTF-16 units
        assertEquals("📦📦", Texts.optional("📦📦", "f", 2));
        assertThrows(InvalidValueException.class, () -> Texts.optional("abc", "f", 2));
    }

    @Test
    void rejectsNulAndMissingRequiredValues() {
        assertThrows(InvalidValueException.class, () -> Texts.optional("a\0b", "f", 10));
        assertThrows(InvalidValueException.class, () -> Texts.required(" ", "f", 10));
        assertThrows(InvalidValueException.class, () -> Texts.optional("a\uD800b", "f", 10));
    }
}
