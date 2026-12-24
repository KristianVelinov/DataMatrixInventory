package com.inventory.desktop.documents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class OpenFilesTest {

    @Test
    void opensOnlyKindsThatCannotRunAnything() {
        assertTrue(OpenFiles.mayOpen("manual.pdf"));
        assertTrue(OpenFiles.mayOpen("PHOTO.JPG"));
        for (String name : List.of("setup.exe", "run.bat", "script.ps1", "page.html", "drawing.svg",
                "macro.docm", "tool.jar", "link.lnk", "manual.pdf.exe", "pdf", "noextension", "trailing.")) {
            assertFalse(OpenFiles.mayOpen(name), name);
        }
        assertFalse(OpenFiles.mayOpen(null));
    }

    @Test
    void localNamesStayInsideTheirFolder() {
        assertEquals(".._.._evil.txt", OpenFiles.localName("../../evil.txt"));
        assertEquals("a_b_c_.txt", OpenFiles.localName("a:b*c?.txt"));
        assertEquals("file_CON.txt", OpenFiles.localName("CON.txt"));
        assertEquals("file_", OpenFiles.localName(".."));
        assertEquals("Ръководство.pdf", OpenFiles.localName("Ръководство.pdf"));
    }

    @Test
    void longNamesKeepTheirExtension() {
        String name = OpenFiles.localName("a".repeat(300) + ".pdf");

        assertEquals(120, name.length());
        assertTrue(name.endsWith(".pdf"));
    }

    @Test
    void trailingDotsCannotChangeTheExtension() {
        assertEquals("program.exe", OpenFiles.localName("program.exe. . "));
        assertFalse(OpenFiles.mayOpen("program.pdf.exe "));
    }
}
