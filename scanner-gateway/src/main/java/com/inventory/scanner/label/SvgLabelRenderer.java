package com.inventory.scanner.label;

import static com.inventory.scanner.label.LabelLayout.QUIET_ZONE;
import static com.inventory.scanner.label.LabelLayout.number;

import com.inventory.scanner.datamatrix.SymbolMatrix;
import java.nio.charset.StandardCharsets;

public final class SvgLabelRenderer implements LabelRenderer {

    @Override
    public String format() {
        return "svg";
    }

    @Override
    public String contentType() {
        return "image/svg+xml";
    }

    @Override
    public byte[] render(SymbolMatrix symbol, String text, LabelSpec spec) {
        int width = LabelLayout.width(symbol.size());
        int height = LabelLayout.height(symbol.size(), spec.caption());
        StringBuilder svg = new StringBuilder();
        svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(number(width * spec.moduleMm()))
                .append("mm\" height=\"").append(number(height * spec.moduleMm()))
                .append("mm\" viewBox=\"0 0 ").append(width).append(' ').append(height).append("\">\n")
                .append("<rect width=\"").append(width).append("\" height=\"").append(height)
                .append("\" fill=\"#fff\"/>\n")
                .append("<path fill=\"#000\" shape-rendering=\"crispEdges\" d=\"");
        // One rectangle per horizontal run of dark modules.
        for (int row = 0; row < symbol.size(); row++) {
            for (int column = 0; column < symbol.size(); column++) {
                int start = column;
                while (column < symbol.size() && symbol.isDark(row, column)) {
                    column++;
                }
                if (column > start) {
                    svg.append('M').append(start + QUIET_ZONE).append(' ').append(row + QUIET_ZONE)
                            .append('h').append(column - start).append("v1h-").append(column - start).append('z');
                }
            }
        }
        svg.append("\"/>\n");
        if (spec.caption()) {
            svg.append("<text x=\"").append(number(width / 2.0)).append("\" y=\"")
                    .append(number(LabelLayout.CAPTION_BASELINE))
                    .append("\" font-family=\"Helvetica, Arial, sans-serif\" font-size=\"")
                    .append(number(LabelLayout.CAPTION_SIZE))
                    .append("\" text-anchor=\"middle\">").append(escape(text)).append("</text>\n");
        }
        return svg.append("</svg>\n").toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
