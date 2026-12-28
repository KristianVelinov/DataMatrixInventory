package com.inventory.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class QueryTest {

    @Test
    void aPathWithoutParametersStaysAsItIs() {
        assertEquals("/a/b", Query.of("/a/b").toString());
    }

    @Test
    void leavesOutParametersWithoutAValue() {
        String path = Query.of("/items").add("q", null).add("category", "  ").add("page", 2).toString();

        assertEquals("/items?page=2", path);
    }

    @Test
    void startsWithAQuestionMarkAndContinuesWithAmpersands() {
        assertEquals("/items?a=1&b=2", Query.of("/items").add("a", 1).add("b", 2).toString());
    }

    @Test
    void encodesSpacesAndReservedCharacters() {
        assertEquals("/items?q=a%20b%26c%3Dd", Query.of("/items").add("q", "a b&c=d").toString());
    }

    @Test
    void encodesNonLatinText() {
        assertEquals("/items?q=%D0%91%D1%8E%D1%80%D0%BE", Query.of("/items").add("q", "Бюро").toString());
    }

    @Test
    void aSlashInASegmentDoesNotStartANewSegment() {
        assertEquals("a%2Fb", Query.segment("a/b"));
    }

    @Test
    void aSegmentOfOnlyDotsIsEscapedSoItIsNotReadAsAFolder() {
        assertEquals("%2E%2E", Query.segment(".."));
        assertEquals("%2E", Query.segment("."));
        assertEquals("a.b", Query.segment("a.b"));
    }
}
