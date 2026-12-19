package com.inventory.api.label;

/**
 * Told when IDs come into or go out of existence. Implementations must not throw: a label can
 * always be produced later, so it never makes a saved change fail.
 */
public interface LabelNotifier {

    void created(String id);

    void removed(String id);
}
