package com.inventory.desktop.documents;

import com.inventory.client.model.Document;
import com.inventory.client.model.DocumentPage;
import com.inventory.client.model.DocumentQuery;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.PagedTable;
import com.inventory.desktop.ui.PickerDialog;
import java.util.function.Consumer;
import javafx.stage.Window;

/** Choosing a stored document. */
final class DocumentPicker {

    private DocumentPicker() {
    }

    static void show(Workspace workspace, Window owner, Consumer<Document> chosen) {
        PickerDialog<Document> picker = new PickerDialog<>(
                workspace.tasks(), owner, "Choose a document", "document",
                (text, page) -> () -> {
                    DocumentPage found = workspace.client().documents()
                            .search(new DocumentQuery(text, null, null, page, 20));
                    return new PagedTable.Slice<>(
                            found.documents(), found.page(), found.totalPages(), found.totalItems());
                },
                Document::id);
        picker.table()
                .column("Title", 260, Document::title)
                .column("Type", 110, document -> Format.word(document.type()))
                .column("File or link", 220, document ->
                        document.isFile() ? document.fileName() : document.url());
        picker.show(chosen);
    }
}
