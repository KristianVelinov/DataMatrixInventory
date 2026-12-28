package com.inventory.desktop.items;

import com.inventory.client.ApiException;
import com.inventory.client.model.Archive;
import com.inventory.client.model.Box;
import com.inventory.client.model.Document;
import com.inventory.client.model.DocumentQuery;
import com.inventory.client.model.Item;
import com.inventory.client.model.ItemPage;
import com.inventory.client.model.ItemQuery;
import com.inventory.client.model.ItemRow;
import com.inventory.client.model.Placement;
import com.inventory.client.model.Purchase;
import com.inventory.desktop.Screen;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.documents.DocumentActions;
import com.inventory.desktop.labels.LabelDialog;
import com.inventory.desktop.shared.BoxPicker;
import com.inventory.desktop.shared.ItemTables;
import com.inventory.desktop.ui.DetailPane;
import com.inventory.desktop.ui.Dialogs;
import com.inventory.desktop.ui.Fields;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.Layouts;
import com.inventory.desktop.ui.Master;
import com.inventory.desktop.ui.PagedTable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/** Finding items, and everything that can be done with one. */
public final class ItemsScreen implements Screen {

    private static final int PAGE_SIZE = 25;

    /** An item with what is shown around it. */
    private record Detail(Item item, Box box, List<Document> documents, long documentCount, String problem) {
    }

    private final Workspace workspace;
    private final DocumentActions documents;
    private final PagedTable<ItemRow> table;
    private final DetailPane detail;
    private final Node view;

    private final TextField search = Fields.text("Search title, description…", 210);
    private final TextField category = Fields.text("Category", 120);
    private final TextField manufacturer = Fields.text("Manufacturer", 130);
    private final ComboBox<Archive> archive =
            Fields.choice(Arrays.asList(Archive.values()), Archive.ACTIVE, Format::word);
    private final Button boxFilter;
    private final Button clearBox;
    private String boxId;
    private String shown;

    public ItemsScreen(Workspace workspace) {
        this.workspace = workspace;
        this.documents = new DocumentActions(workspace);
        this.table = ItemTables.basics(new PagedTable<>(workspace.tasks(), this::page, ItemRow::id, "item"))
                .column("Where", 160, ItemTables::where)
                .onSelect(row -> showDetail(row.id()));
        this.detail = new DetailPane(workspace.tasks(), "Select an item to see everything about it.")
                .onGone(this::forgetShown);

        boxFilter = Layouts.button("Any box", () -> BoxPicker.show(workspace, workspace.window(),
                box -> filterByBox(box.id(), box.name())));
        clearBox = Layouts.button("✕", () -> filterByBox(null, null));
        clearBox.setVisible(false);
        clearBox.setManaged(false);
        Fields.onSearch(search, table::firstPage);
        Fields.onSearch(category, table::firstPage);
        Fields.onSearch(manufacturer, table::firstPage);
        archive.setOnAction(event -> table.firstPage());

        FlowPane filters = Layouts.toolbar(
                search, category, manufacturer, Layouts.row(boxFilter, clearBox), archive);
        if (workspace.canWrite()) {
            filters.getChildren().add(Layouts.primary("New item", () -> ItemForms.create(
                    workspace, Placement.NOWHERE, null, item -> changed(item.id()))));
        }
        this.view = Master.of(filters, table.view(), detail);
    }

    @Override
    public String title() {
        return "Items";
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

    /** Shows one item, whether or not the list contains it. */
    public void open(String id) {
        if (table.selection() != null && !table.selection().id().equals(id)) {
            table.table().getSelectionModel().clearSelection();
        }
        showDetail(id);
    }

    private java.util.concurrent.Callable<PagedTable.Slice<ItemRow>> page(int page) {
        ItemQuery query = new ItemQuery(search.getText(), category.getText(), manufacturer.getText(),
                boxId, archive.getValue(), page, PAGE_SIZE);
        return () -> {
            ItemPage found = workspace.client().items().search(query);
            return new PagedTable.Slice<>(found.items(), found.page(), found.totalPages(), found.totalItems());
        };
    }

    private void filterByBox(String id, String name) {
        boxId = id;
        boxFilter.setText(id == null ? "Any box" : "In " + name);
        clearBox.setVisible(id != null);
        clearBox.setManaged(id != null);
        table.firstPage();
    }

    private void changed(String id) {
        table.reload();
        showDetail(id);
    }

    private void showDetail(String id) {
        shown = id;
        detail.load(() -> fetch(id), this::render);
    }

    private Detail fetch(String id) {
        Item item = workspace.client().items().get(id);
        Box box = boxOf(item);
        try {
            var found = workspace.client().documents().search(new DocumentQuery(null, null, id, 0, 100));
            return new Detail(item, box, found.documents(), found.totalItems(), null);
        } catch (ApiException e) {
            if (e.isSignedOut()) {
                throw e;
            }
            // The item is still worth showing without its documents.
            return new Detail(item, box, List.of(), 0, e.getMessage());
        }
    }

    private Box boxOf(Item item) {
        String id = item.placement() == null ? null : item.placement().boxId();
        return id == null ? null : workspace.client().boxes().get(id);
    }

    /** Edits the item as it is now, which may be newer than what is on the screen. */
    private void edit(String id) {
        workspace.tasks().run(() -> fetch(id), now -> ItemForms.edit(
                workspace, now.item(), label(now.box()), item -> changed(item.id()), () -> {
                    changed(id);
                    edit(id);
                }));
    }

    private static String label(Box box) {
        return box == null ? null : box.name() + " (" + box.id() + ")";
    }

    private Node[] render(Detail now) {
        Item item = now.item();
        List<Node> nodes = new ArrayList<>();
        nodes.add(new VBox(2,
                Layouts.title(item.title()),
                Layouts.hint(item.id() + (item.archived()
                        ? " · archived " + Format.moment(item.archivedAt())
                        : ""))));

        FlowPane actions = Layouts.toolbar();
        if (workspace.canWrite()) {
            actions.getChildren().addAll(
                    Layouts.primary("Edit", () -> edit(item.id())),
                    Layouts.button("Move", () -> ItemForms.move(
                            workspace, item, label(now.box()), moved -> changed(moved.id()))),
                    item.archived()
                            ? Layouts.button("Restore", () -> setArchived(item.id(), false))
                            : Layouts.button("Archive", () -> setArchived(item.id(), true)));
        }
        actions.getChildren().add(
                Layouts.button("Label…", () -> LabelDialog.show(workspace, item.id(), item.title())));
        if (workspace.canWrite()) {
            actions.getChildren().add(Layouts.danger("Delete", () -> delete(item)));
        }
        nodes.add(actions);

        nodes.add(Layouts.card(Layouts.facts(
                "Category", item.category(),
                "Manufacturer", item.manufacturer(),
                "Quantity", Integer.toString(item.quantity()),
                "Description", item.description(),
                "Notes", item.notes())));

        VBox placement = Layouts.card(Layouts.heading("Placement"));
        if (now.box() != null) {
            Hyperlink link = new Hyperlink(label(now.box()));
            link.setOnAction(event -> workspace.showBox(now.box().id()));
            placement.getChildren().addAll(link, Layouts.facts("Box location", now.box().location()));
        } else {
            String location = item.placement() == null ? null : item.placement().location();
            placement.getChildren().add(Layouts.facts("Location", location));
        }
        nodes.add(placement);

        Purchase purchase = item.purchase();
        if (purchase != null) {
            VBox card = Layouts.card(Layouts.heading("Purchase"), Layouts.facts(
                    "Total price", Format.money(purchase.price()),
                    "Date", Format.text(purchase.date()),
                    "Supplier", purchase.supplier(),
                    "Web page", purchase.url()));
            if (purchase.url() != null && purchase.url().matches("(?i)https?://.+")) {
                card.getChildren().add(Layouts.button(
                        "Open web page", () -> workspace.openExternally(purchase.url())));
            }
            nodes.add(card);
        }

        nodes.add(documentCard(now));
        nodes.add(Layouts.hint("Created " + Format.moment(item.createdAt())
                + " · changed " + Format.moment(item.updatedAt())));
        return nodes.toArray(Node[]::new);
    }

    private Node documentCard(Detail now) {
        String itemId = now.item().id();
        VBox card = Layouts.card(Layouts.heading("Documents"));
        if (now.problem() != null) {
            card.getChildren().add(Layouts.hint(now.problem()));
            return card;
        }
        Consumer<Document> updated = document -> changed(itemId);
        if (now.documents().isEmpty()) {
            card.getChildren().add(Layouts.hint("Nothing attached."));
        }
        for (Document document : now.documents()) {
            Label name = new Label(document.title());
            name.setWrapText(true);
            FlowPane buttons = Layouts.toolbar(
                    Layouts.button("Open", () -> documents.open(document)));
            if (document.isFile()) {
                buttons.getChildren().add(Layouts.button("Save as…", () -> documents.save(document)));
            }
            if (workspace.canWrite()) {
                buttons.getChildren().add(Layouts.button(
                        "Detach", () -> documents.detach(document.id(), itemId, updated)));
            }
            VBox row = new VBox(4, name, Layouts.hint(Format.word(document.type()) + " · "
                    + (document.isFile() ? Format.size(document.sizeBytes()) : "link")), buttons);
            row.getStyleClass().add("entry");
            card.getChildren().add(row);
        }
        if (now.documentCount() > now.documents().size()) {
            card.getChildren().add(Layouts.hint(
                    "Showing " + now.documents().size() + " of " + now.documentCount()
                            + ". See the Documents screen for the rest."));
        }
        if (workspace.canWrite()) {
            card.getChildren().add(Layouts.toolbar(
                    Layouts.button("Upload file…", () -> documents.upload(itemId, updated)),
                    Layouts.button("Add link…", () -> documents.addLink(itemId, updated)),
                    Layouts.button("Attach existing…", () -> documents.attachExisting(itemId, updated))));
        }
        return card;
    }

    private void setArchived(String id, boolean archived) {
        workspace.tasks().run(
                () -> archived
                        ? workspace.client().items().archive(id)
                        : workspace.client().items().restore(id),
                item -> {
                    workspace.notify((archived ? "Archived " : "Restored ") + id);
                    changed(id);
                });
    }

    private void delete(Item item) {
        Dialogs.confirm(workspace.window(),
                "Permanently delete \"" + item.title() + "\" (" + item.id() + ")? This cannot be "
                        + "undone: the record and its label are removed, and the ID is not used again. "
                        + "Its documents stay on the Documents screen."
                        + (item.archived() ? "" : " To keep the record, archive the item instead."),
                "Delete permanently",
                () -> workspace.tasks().act(() -> workspace.client().items().delete(item.id()), () -> {
                    workspace.notify("Deleted " + item.id());
                    if (item.id().equals(shown)) {
                        detail.clear();
                        forgetShown();
                    } else {
                        table.reload();
                    }
                }));
    }

    private void forgetShown() {
        shown = null;
        table.reload();
    }
}
