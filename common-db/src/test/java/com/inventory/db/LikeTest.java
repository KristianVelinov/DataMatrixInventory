package com.inventory.db;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LikeTest {

    @Test
    void wildcardsAreEscaped() {
        assertEquals("%50\\%\\_a\\\\b%", Like.contains("50%_a\\b"));
    }
}
