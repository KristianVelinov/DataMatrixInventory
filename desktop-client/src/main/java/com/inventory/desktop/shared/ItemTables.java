package com.inventory.desktop.shared;

import com.inventory.client.model.ItemRow;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.PagedTable;

/** The columns item lists share. */
public final class ItemTables {

    private ItemTables() {
    }

    public static String where(ItemRow row) {
        if (row.boxId() != null) {
            String box = Format.text(row.boxName()) + " (" + row.boxId() + ")";
            return row.location() == null ? box : box + ", " + row.location();
        }
        return Format.text(row.location());
    }

    public static String title(ItemRow row) {
        return row.archived() ? row.title() + " (archived)" : row.title();
    }

    /** ID, title, category, quantity and price. */
    public static PagedTable<ItemRow> basics(PagedTable<ItemRow> table) {
        return table
                .column("ID", 85, ItemRow::id)
                .column("Title", 190, ItemTables::title)
                .column("Category", 100, row -> Format.text(row.category()))
                .column("Qty", 45, row -> Integer.toString(row.quantity()))
                .column("Price", 70, row -> Format.money(row.price()));
    }
}
