package com.inventory.scanner.label;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inventory.common.error.InvalidValueException;
import com.inventory.scanner.datamatrix.DataMatrixEncoder;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

class LabelRendererTest {

    private final LabelService labels = new LabelService(new DataMatrixEncoder(),
            List.of(new SvgLabelRenderer(), new PdfLabelRenderer(), new PngLabelRenderer()));

    private Locale original;

    /** A language that writes decimals with a comma, which must not leak into the files. */
    @BeforeEach
    void useBulgarian() {
        original = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("bg-BG"));
    }

    @AfterEach
    void restore() {
        Locale.setDefault(original);
    }

    @Test
    void svgHasThePhysicalSizeAndACaption()
            throws IOException, SAXException, ParserConfigurationException {
        LabelService.Label label = labels.create("A0000001", "SVG", new LabelSpec(0.5, true));

        Element svg = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(label.content()))
                .getDocumentElement();

        assertEquals("A0000001.svg", label.fileName());
        assertEquals("8mm", svg.getAttribute("width"));
        assertEquals("9mm", svg.getAttribute("height"));
        assertEquals("A0000001", svg.getElementsByTagName("text").item(0).getTextContent());
    }

    @Test
    void pdfOffsetsPointAtTheirObjects() {
        LabelService.Label label = labels.create("B0000042", "pdf", new LabelSpec(0.5, true));
        String pdf = new String(label.content(), StandardCharsets.US_ASCII);

        assertTrue(pdf.startsWith("%PDF-1.4"));
        assertTrue(pdf.contains("/MediaBox [0 0 22.6772 25.5118]"), pdf);
        assertTrue(pdf.contains("(B0000042) Tj"));
        int table = Integer.parseInt(pdf.substring(pdf.indexOf("startxref\n") + 10).split("\n")[0]);
        assertTrue(pdf.startsWith("xref", table));
        Matcher entry = Pattern.compile("(\\d{10}) 00000 n ").matcher(pdf);
        int object = 0;
        while (entry.find()) {
            object++;
            assertTrue(pdf.startsWith(object + " 0 obj", Integer.parseInt(entry.group(1))), "object " + object);
        }
        assertEquals(5, object);
        Matcher stream = Pattern.compile("/Length (\\d+) >>\nstream\n(.*?)endstream", Pattern.DOTALL)
                .matcher(pdf);
        assertTrue(stream.find());
        assertEquals(Integer.parseInt(stream.group(1)), stream.group(2).length());
    }

    @Test
    void pngIsSquareWithAQuietZone() throws IOException {
        LabelService.Label label = labels.create("A0000001", "png", new LabelSpec(1.0, true));

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(label.content()));

        assertEquals(16 * 24, image.getWidth());
        assertEquals(image.getWidth(), image.getHeight());
        assertEquals(0xFFFFFF, image.getRGB(0, 0) & 0xFFFFFF);
        // The top left module of the symbol, inside the two-module quiet zone, is dark.
        assertEquals(0, image.getRGB(2 * 24, 2 * 24) & 0xFFFFFF);
    }

    @Test
    void refusesBadRequests() {
        assertThrows(InvalidValueException.class,
                () -> labels.create("A1", "svg", new LabelSpec(1, true)));
        assertThrows(InvalidValueException.class,
                () -> labels.create("A0000001", "gif", new LabelSpec(1, true)));
        for (double size : new double[] {0, 0.1, 11, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(InvalidValueException.class, () -> new LabelSpec(size, true));
        }
    }
}
