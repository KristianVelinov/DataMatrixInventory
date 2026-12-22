package com.inventory.scanner.label;

import static com.inventory.scanner.label.LabelLayout.QUIET_ZONE;
import static com.inventory.scanner.label.LabelLayout.number;

import com.inventory.scanner.datamatrix.SymbolMatrix;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * A one-page PDF exactly the size of the label, written directly: vector squares and the
 * built-in Helvetica font. Print at 100 % ("actual size").
 */
public final class PdfLabelRenderer implements LabelRenderer {

    private static final double POINTS_PER_MM = 72 / 25.4;
    /** Helvetica advance widths in thousandths of the font size. */
    private static final int DIGIT_WIDTH = 556;
    private static final int LETTER_WIDTH = 667; // A and B

    @Override
    public String format() {
        return "pdf";
    }

    @Override
    public String contentType() {
        return "application/pdf";
    }

    @Override
    public byte[] render(SymbolMatrix symbol, String text, LabelSpec spec) {
        double unit = spec.moduleMm() * POINTS_PER_MM;
        int width = LabelLayout.width(symbol.size());
        int height = LabelLayout.height(symbol.size(), spec.caption());

        // PDF measures y upwards from the bottom of the page.
        StringBuilder drawing = new StringBuilder("0 g\n");
        for (int row = 0; row < symbol.size(); row++) {
            for (int column = 0; column < symbol.size(); column++) {
                int start = column;
                while (column < symbol.size() && symbol.isDark(row, column)) {
                    column++;
                }
                if (column > start) {
                    drawing.append(number((start + QUIET_ZONE) * unit)).append(' ')
                            .append(number((height - row - QUIET_ZONE - 1) * unit)).append(' ')
                            .append(number((column - start) * unit)).append(' ')
                            .append(number(unit)).append(" re\n");
                }
            }
        }
        drawing.append("f\n");
        if (spec.caption()) {
            double fontSize = LabelLayout.CAPTION_SIZE * unit;
            double textWidth = text.chars()
                    .map(c -> Character.isDigit(c) ? DIGIT_WIDTH : LETTER_WIDTH)
                    .sum() * fontSize / 1000;
            drawing.append("BT /F1 ").append(number(fontSize)).append(" Tf ")
                    .append(number((width * unit - textWidth) / 2)).append(' ')
                    .append(number((height - LabelLayout.CAPTION_BASELINE) * unit))
                    .append(" Td (").append(escape(text)).append(") Tj ET\n");
        }

        return document(List.of(
                "<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + number(width * unit) + " " + number(height * unit)
                        + "] /Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>",
                "<< /Length " + drawing.length() + " >>\nstream\n" + drawing + "endstream",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"));
    }

    /** Assembles numbered objects with the cross-reference table of their byte offsets. */
    private static byte[] document(List<String> objects) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        write(out, "%PDF-1.4\n");
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            write(out, (i + 1) + " 0 obj\n" + objects.get(i) + "\nendobj\n");
        }
        int tableStart = out.size();
        write(out, "xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n");
        for (int offset : offsets) {
            String padded = "0000000000" + offset;
            write(out, padded.substring(padded.length() - 10) + " 00000 n \n");
        }
        write(out, "trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n"
                + tableStart + "\n%%EOF\n");
        return out.toByteArray();
    }

    private static void write(ByteArrayOutputStream out, String ascii) {
        out.writeBytes(ascii.getBytes(StandardCharsets.US_ASCII));
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }
}
