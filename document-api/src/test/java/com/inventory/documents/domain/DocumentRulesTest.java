package com.inventory.documents.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.inventory.common.error.InvalidValueException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DocumentRulesTest {

    @Test
    void linksMustBeHttpsAddresses() {
        new ExternalLink("https://example.com/manual.pdf?v=2#page=3");
        new ExternalLink("HTTPS://пример.бг/ръководство%201");
        for (String bad : new String[] {
            null, "", "http://example.com", "ftp://example.com", "file:///etc/passwd", "javascript:alert(1)",
            "example.com", "https://", "https:///path", "https://user:secret@example.com", "https://a b.com"}) {
            assertThrows(InvalidValueException.class, () -> new ExternalLink(bad), String.valueOf(bad));
        }
    }

    @Test
    void fileNamesMustNotBePaths() {
        assertEquals("Ръководство (2).pdf",
                new FileDescription(" Ръководство (2).pdf ", "application/pdf").fileName());
        for (String bad : new String[] {null, " ", "a/b.pdf", "..\\b.pdf", ".", "..", "a\nb", "x".repeat(256)}) {
            assertThrows(InvalidValueException.class,
                    () -> new FileDescription(bad, null), String.valueOf(bad));
        }
    }

    @Test
    void contentTypesAreReducedToTheMediaType() {
        assertEquals("text/plain", new FileDescription("a", "Text/Plain; charset=utf-8").contentType());
        assertEquals("application/octet-stream", new FileDescription("a", null).contentType());
        for (String bad : new String[] {"nonsense", "a/b c", "text/html\r\nX: y"}) {
            assertThrows(InvalidValueException.class, () -> new FileDescription("a", bad), bad);
        }
    }

    @Test
    void onlyLinksCanChangeWhereTheyPoint() {
        Document link = document(new ExternalLink("https://a.example"));
        Document file = document(new StoredFile(
                new FileDescription("a.pdf", null), 1, "0".repeat(64), "0".repeat(32)));

        assertEquals(new ExternalLink("https://b.example"),
                link.edited(DocumentType.OTHER, "t", "https://b.example").content());
        assertThrows(InvalidValueException.class, () -> link.edited(DocumentType.OTHER, "t", null));
        assertEquals(file.content(), file.edited(DocumentType.MANUAL, "new", null).content());
        assertThrows(InvalidValueException.class,
                () -> file.edited(DocumentType.MANUAL, "new", "https://b.example"));
    }

    @Test
    void parsesIdentifiersStrictly() {
        assertThrows(InvalidValueException.class, () -> DocumentId.parse("1-2-3-4-5"));
        assertThrows(InvalidValueException.class, () -> new ItemId("B0000001"));
        assertThrows(InvalidValueException.class, () -> DocumentType.parse("invoice"));
        assertEquals(DocumentType.MANUAL, DocumentType.parse("manual"));
    }

    private static Document document(DocumentContent content) {
        return new Document(DocumentId.random(), DocumentType.OTHER, "t", content, List.of(),
                Instant.EPOCH, Instant.EPOCH, 0);
    }
}
