package com.inventory.desktop.shared;

import com.inventory.client.model.Box;
import com.inventory.client.model.BoxPage;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.PagedTable;
import com.inventory.desktop.ui.PickerDialog;
import java.util.function.Consumer;
import javafx.stage.Window;

/** Choosing a box. */
public final class BoxPicker {

    private BoxPicker() {
    }

    public static void show(Workspace workspace, Window owner, Consumer<Box> chosen) {
        PickerDialog<Box> picker = new PickerDialog<>(workspace.tasks(), owner, "Choose a box", "box",
                (text, page) -> () -> {
                    BoxPage found = workspace.client().boxes().search(text, page, 20);
                    return new PagedTable.Slice<>(
                            found.boxes(), found.page(), found.totalPages(), found.totalItems());
                },
                Box::id);
        picker.table()
                .column("ID", 80, Box::id)
                .column("Name", 200, Box::name)
                .column("Location", 160, box -> Format.text(box.location()))
                .column("Items", 65, box -> Long.toString(box.itemCount()));
        picker.show(chosen);
    }
}
