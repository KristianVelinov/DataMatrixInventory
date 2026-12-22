package com.inventory.scanner.label;

import static com.inventory.scanner.label.LabelLayout.QUIET_ZONE;

import com.inventory.scanner.datamatrix.SymbolMatrix;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

/**
 * A black and white image of the symbol with its quiet zone, about 600 dpi. No caption: text
 * would depend on the fonts installed on the server.
 */
public final class PngLabelRenderer implements LabelRenderer {

    private static final double DOTS_PER_MM = 600 / 25.4;

    @Override
    public String format() {
        return "png";
    }

    @Override
    public String contentType() {
        return "image/png";
    }

    @Override
    public byte[] render(SymbolMatrix symbol, String text, LabelSpec spec) {
        int scale = Math.max(1, (int) Math.round(spec.moduleMm() * DOTS_PER_MM));
        int side = LabelLayout.width(symbol.size()) * scale;
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_BYTE_BINARY);
        WritableRaster pixels = image.getRaster();
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                int row = y / scale - QUIET_ZONE;
                int column = x / scale - QUIET_ZONE;
                boolean dark = row >= 0 && row < symbol.size() && column >= 0 && column < symbol.size()
                        && symbol.isDark(row, column);
                pixels.setSample(x, y, 0, dark ? 0 : 1);
            }
        }
        return write(image, (int) Math.round(scale / spec.moduleMm() * 1000));
    }

    /** Stores the resolution in the file, so it prints at the requested physical size. */
    private static byte[] write(BufferedImage image, int dotsPerMetre) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("png").next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(bytes)) {
            IIOMetadata metadata = writer.getDefaultImageMetadata(new ImageTypeSpecifier(image), null);
            IIOMetadataNode resolution = new IIOMetadataNode("pHYs");
            resolution.setAttribute("pixelsPerUnitXAxis", Integer.toString(dotsPerMetre));
            resolution.setAttribute("pixelsPerUnitYAxis", Integer.toString(dotsPerMetre));
            resolution.setAttribute("unitSpecifier", "meter");
            IIOMetadataNode root = new IIOMetadataNode("javax_imageio_png_1.0");
            root.appendChild(resolution);
            metadata.mergeTree("javax_imageio_png_1.0", root);
            writer.setOutput(out);
            writer.write(null, new IIOImage(image, null, metadata), null);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create the PNG image", e);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }
}
