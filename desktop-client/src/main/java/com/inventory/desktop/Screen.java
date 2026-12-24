package com.inventory.desktop;

import javafx.scene.Node;

/** One entry of the sidebar. */
public interface Screen {

    String title();

    Node view();

    /** Loads what is shown again. */
    void refresh();
}
