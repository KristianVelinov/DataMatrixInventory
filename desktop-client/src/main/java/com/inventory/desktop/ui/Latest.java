package com.inventory.desktop.ui;

/**
 * Keeps an answer that arrives late from overwriting a newer one, for example while the user
 * keeps typing in a search field.
 */
public final class Latest {

    private int issued;

    /** Returns a test that is true while no later request has been issued. */
    public java.util.function.BooleanSupplier next() {
        int mine = ++issued;
        return () -> mine == issued;
    }
}
