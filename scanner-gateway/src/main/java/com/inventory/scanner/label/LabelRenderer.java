package com.inventory.scanner.label;

import com.inventory.scanner.datamatrix.SymbolMatrix;

/** Turns a symbol into a printable file. Add a format by adding an implementation. */
public interface LabelRenderer {

    /** The format name and file extension, e.g. {@code svg}. */
    String format();

    String contentType();

    /** @param text the ID the symbol encodes */
    byte[] render(SymbolMatrix symbol, String text, LabelSpec spec);
}
