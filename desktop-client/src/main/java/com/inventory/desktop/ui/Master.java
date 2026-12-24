package com.inventory.desktop.ui;

import javafx.scene.Node;
import javafx.scene.control.SplitPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** The layout of a list screen: filters and table on the left, details on the right. */
public final class Master {

    private Master() {
    }

    public static Node of(Node filters, Region list, DetailPane detail) {
        VBox left = new VBox(10, filters, list);
        VBox.setVgrow(list, Priority.ALWAYS);
        left.getStyleClass().add("list-side");
        left.setMinWidth(440);
        SplitPane split = new SplitPane(left, detail.view());
        split.setDividerPositions(0.6);
        SplitPane.setResizableWithParent(detail.view(), false);
        return split;
    }
}
