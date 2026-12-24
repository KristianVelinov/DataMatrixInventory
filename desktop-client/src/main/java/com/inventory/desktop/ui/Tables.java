package com.inventory.desktop.ui;

import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.TableColumn;

public final class Tables {

    private static final double NARROW = 100;

    private Tables() {
    }

    /**
     * A column of text. Sorting by clicking is off: it would only sort the page shown.
     *
     * @param width relative to the other columns
     */
    public static <T> TableColumn<T, String> column(String title, double width, Function<T, String> text) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        column.setPrefWidth(width);
        // The table shares spare room equally unless short columns are held to their size.
        if (width < NARROW) {
            column.setMinWidth(width);
            column.setMaxWidth(width * 1.2);
        } else {
            column.setMinWidth(NARROW * 0.6);
        }
        column.setSortable(false);
        column.setReorderable(false);
        return column;
    }
}
