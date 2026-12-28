package com.inventory.desktop.documents;

import com.inventory.client.model.Document;
import com.inventory.client.model.DocumentPage;
import com.inventory.client.model.DocumentQuery;
import com.inventory.client.model.DocumentType;
import com.inventory.desktop.Screen;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.shared.ItemPicker;
import com.inventory.desktop.ui.DetailPane;
import com.inventory.desktop.ui.Fields;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.Layouts;
import com.inventory.desktop.ui.Master;
import com.inventory.desktop.ui.PagedTable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/** All files and links of the group. */
public final class DocumentsScreen implements Screen {

    private static final int PAGE_SIZE = 25;

    private final Workspace workspace;
    private final DocumentActions actions;
    private final PagedTable<Document> table;
    private final DetailPane detail;
    private final Node view;
    private final TextField search = Fields.text("Search title, file name…", 220);
    private final ComboBox<DocumentType> type;
    private final Button itemFilter;
    private final Button clearItem;
    private String itemId;
    private String shown;

    public DocumentsScreen(Workspace workspace) {
        this.workspace = workspace;
        this.actions = new DocumentActions(workspace);
        this.table = new PagedTable<Document>(workspace.tasks(), this::page, Document::id, "document")
                .column("Title", 220, Document::title)
                .column("Type", 100, document -> Format.word(document.type()))
                .column("Content", 90, document ->
                        document.isFile() ? Format.size(document.sizeBytes()) : "Link")
                .column("Items", 65, document -> Integer.toString(document.itemIds().size()))
                .column("Changed", 130, document -> Format.moment(document.updatedAt()))
                .onSelect(document -> showDetail(document.id()))
                .onOpen(actions::open);
        this.detail = new DetailPane(workspace.tasks(), "Select a document to see everything about it.")
                .onGone(this::forgetShown);

        List<DocumentType> types = new ArrayList<>();
        types.add(null);
        types.addAll(Arrays.asList(DocumentType.values()));
        type = Fields.choice(types, null, Format::word);
        type.setPromptText("All types");
        type.setButtonCell(new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(DocumentType value, boolean empty) {
                super.updateItem(value, empty);
                setText(value == null ? "All types" : Format.word(value));
            }
        });
        type.setCellFactory(list -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(DocumentType value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? "" : value == null ? "All types" : Format.word(value));
            }
        });
        type.setOnAction(event -> table.firstPage());

        itemFilter = Layouts.button("Any item", () -> ItemPicker.show(workspace, workspace.window(),
                row -> filterByItem(row.id(), row.title())));
        clearItem = Layouts.button("✕", () -> filterByItem(null, null));
        clearItem.setVisible(false);
        clearItem.setManaged(false);
        Fields.onSearch(search, table::firstPage);

        FlowPane filters = Layouts.toolbar(search, type, Layouts.row(itemFilter, clearItem));
        if (workspace.canWrite()) {
            filters.getChildren().addAll(
                    Layouts.primary("Upload file…", () -> actions.upload(null, saved -> changed(saved.id()))),
                    Layouts.button("Add link…", () -> actions.addLink(null, saved -> changed(saved.id()))));
        }
        this.view = Master.of(filters, table.view(), detail);
    }

    @Override
    public String title() {
        return "Documents";
    }

    @Override
    public Node view() {
        return view;
    }

    @Override
    public void refresh() {
        table.reload();
        if (shown != null) {
            showDetail(shown);
        }
    }

    private Callable<PagedTable.Slice<Document>> page(int page) {
        DocumentQuery query =
                new DocumentQuery(search.getText(), type.getValue(), itemId, page, PAGE_SIZE);
        return () -> {
            DocumentPage found = workspace.client().documents().search(query);
            return new PagedTable.Slice<>(
                    found.documents(), found.page(), found.totalPages(), found.totalItems());
        };
    }

    private void filterByItem(String id, String title) {
        itemId = id;
        itemFilter.setText(id == null ? "Any item" : "For " + title);
        clearItem.setVisible(id != null);
        clearItem.setManaged(id != null);
        table.firstPage();
    }

    private void forgetShown() {
        shown = null;
        table.reload();
    }

    private void changed(String id) {
        table.reload();
        showDetail(id);
    }

    private void showDetail(String id) {
        shown = id;
        detail.load(() -> workspace.client().documents().get(id), this::render);
    }

    private void edit(String id) {
        workspace.tasks().run(() -> workspace.client().documents().get(id), document -> actions.edit(
                document, saved -> changed(saved.id()), () -> {
                    changed(id);
                    edit(id);
                }));
    }

    private Node[] render(Document document) {
        List<Node> nodes = new ArrayList<>();
        nodes.add(new VBox(2, Layouts.title(document.title()), Layouts.hint(Format.word(document.type()))));

        FlowPane buttons = Layouts.toolbar(Layouts.primary("Open", () -> actions.open(document)));
        if (document.isFile()) {
            buttons.getChildren().add(Layouts.button("Save as…", () -> actions.save(document)));
        }
        if (workspace.canWrite()) {
            buttons.getChildren().addAll(
                    Layouts.button("Edit", () -> edit(document.id())),
                    Layouts.danger("Delete", () -> actions.delete(document, () -> {
                        detail.clear();
                        forgetShown();
                    })));
        }
        nodes.add(buttons);

        nodes.add(Layouts.card(document.isFile()
                ? Layouts.facts(
                        "File name", document.fileName(),
                        "Size", Format.size(document.sizeBytes()),
                        "Content type", document.contentType(),
                        "SHA-256", document.sha256(),
                        "Added", Format.moment(document.createdAt()),
                        "Changed", Format.moment(document.updatedAt()))
                : Layouts.facts(
                        "Address", document.url(),
                        "Added", Format.moment(document.createdAt()),
                        "Changed", Format.moment(document.updatedAt()))));

        VBox items = Layouts.card(Layouts.heading("Attached to"));
        if (document.itemIds().isEmpty()) {
            items.getChildren().add(Layouts.hint("No item."));
        }
        for (String id : document.itemIds()) {
            Hyperlink link = new Hyperlink(id);
            link.setOnAction(event -> workspace.showItem(id));
            var row = Layouts.row(link, Layouts.spacer());
            if (workspace.canWrite()) {
                row.getChildren().add(Layouts.button(
                        "Detach", () -> actions.detach(document.id(), id, saved -> changed(saved.id()))));
            }
            items.getChildren().add(row);
        }
        if (workspace.canWrite()) {
            items.getChildren().add(Layouts.button(
                    "Attach to item…", () -> actions.attachToItem(document, saved -> changed(saved.id()))));
        }
        nodes.add(items);
        return nodes.toArray(Node[]::new);
    }
}
