package com.inventory.desktop.shared;

import com.inventory.client.model.Archive;
import com.inventory.client.model.ItemPage;
import com.inventory.client.model.ItemQuery;
import com.inventory.client.model.ItemRow;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.PagedTable;
import com.inventory.desktop.ui.PickerDialog;
import java.util.function.Consumer;
import javafx.stage.Window;

/** Choosing an item. */
public final class ItemPicker {

    private ItemPicker() {
    }

    public static void show(Workspace workspace, Window owner, Consumer<ItemRow> chosen) {
        PickerDialog<ItemRow> picker = new PickerDialog<>(
                workspace.tasks(), owner, "Choose an item", "item",
                (text, page) -> () -> {
                    ItemPage found = workspace.client().items()
                            .search(new ItemQuery(text, null, null, null, Archive.ACTIVE, page, 20));
                    return new PagedTable.Slice<>(
                            found.items(), found.page(), found.totalPages(), found.totalItems());
                },
                ItemRow::id);
        picker.table()
                .column("ID", 80, ItemRow::id)
                .column("Title", 200, ItemRow::title)
                .column("Category", 110, row -> Format.text(row.category()))
                .column("Where", 150, ItemTables::where);
        picker.show(chosen);
    }
}
