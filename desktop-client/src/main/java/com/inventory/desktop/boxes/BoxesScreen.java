package com.inventory.desktop.boxes;

import com.inventory.client.model.Archive;
import com.inventory.client.model.Box;
import com.inventory.client.model.BoxPage;
import com.inventory.client.model.ItemPage;
import com.inventory.client.model.ItemRow;
import com.inventory.client.model.Placement;
import com.inventory.desktop.Screen;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.items.ItemForms;
import com.inventory.desktop.labels.LabelDialog;
import com.inventory.desktop.shared.ItemPicker;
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
import java.util.concurrent.Callable;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/** Finding boxes, their contents, and everything that can be done with one. */
public final class BoxesScreen implements Screen {

    private static final int PAGE_SIZE = 25;

    private final Workspace workspace;
    private final PagedTable<Box> table;
    private final DetailPane detail;
    private final Node view;
    private final TextField search = Fields.text("Search name, location…", 240);
    private String shown;
    /** The contents list of the box on the screen; kept so that paging survives a reload. */
    private Archive contentsFilter = Archive.ACTIVE;

    public BoxesScreen(Workspace workspace) {
        this.workspace = workspace;
        this.table = new PagedTable<Box>(workspace.tasks(), this::page, Box::id, "box")
                .column("ID", 85, Box::id)
                .column("Name", 180, Box::name)
                .column("Location", 180, box -> Format.text(box.location()))
                .column("Items", 65, box -> Long.toString(box.itemCount()))
                .column("Archived", 85, box -> Long.toString(box.archivedItemCount()))
                .onSelect(box -> showDetail(box.id()));
        this.detail = new DetailPane(workspace.tasks(), "Select a box to see what is in it.")
                .onGone(this::forgetShown);
        Fields.onSearch(search, table::firstPage);
        FlowPane filters = Layouts.toolbar(search);
        if (workspace.canWrite()) {
            filters.getChildren().add(Layouts.primary(
                    "New box", () -> BoxForms.create(workspace, box -> changed(box.id()))));
        }
        this.view = Master.of(filters, table.view(), detail);
    }

    @Override
    public String title() {
        return "Boxes";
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

    /** Shows one box, whether or not the list contains it. */
    public void open(String id) {
        if (table.selection() != null && !table.selection().id().equals(id)) {
            table.table().getSelectionModel().clearSelection();
        }
        showDetail(id);
    }

    private Callable<PagedTable.Slice<Box>> page(int page) {
        String text = search.getText();
        return () -> {
            BoxPage found = workspace.client().boxes().search(text, page, PAGE_SIZE);
            return new PagedTable.Slice<>(found.boxes(), found.page(), found.totalPages(), found.totalItems());
        };
    }

    private void changed(String id) {
        table.reload();
        showDetail(id);
    }

    private void showDetail(String id) {
        shown = id;
        detail.load(() -> workspace.client().boxes().get(id), this::render);
    }

    private void edit(String id) {
        workspace.tasks().run(() -> workspace.client().boxes().get(id), box -> BoxForms.edit(
                workspace, box, saved -> changed(saved.id()), () -> {
                    changed(id);
                    edit(id);
                }));
    }

    private Node[] render(Box box) {
        List<Node> nodes = new ArrayList<>();
        nodes.add(new VBox(2, Layouts.title(box.name()), Layouts.hint(box.id())));

        FlowPane actions = Layouts.toolbar();
        if (workspace.canWrite()) {
            actions.getChildren().addAll(
                    Layouts.primary("Edit", () -> edit(box.id())),
                    Layouts.button("Move", () -> BoxForms.move(workspace, box, moved -> changed(moved.id()))));
        }
        actions.getChildren().add(
                Layouts.button("Label…", () -> LabelDialog.show(workspace, box.id(), box.name())));
        if (workspace.canWrite()) {
            actions.getChildren().add(Layouts.danger("Delete", () -> delete(box)));
        }
        nodes.add(actions);

        nodes.add(Layouts.card(Layouts.facts(
                "Location", box.location(),
                "Description", box.description(),
                "Items", box.itemCount() + " active, " + box.archivedItemCount() + " archived",
                "Changed", Format.moment(box.updatedAt()))));
        nodes.add(contents(box));
        return nodes.toArray(Node[]::new);
    }

    private Node contents(Box box) {
        ComboBox<Archive> filter =
                Fields.choice(Arrays.asList(Archive.values()), contentsFilter, Format::word);
        PagedTable<ItemRow> items = new PagedTable<ItemRow>(workspace.tasks(), page -> {
            Archive archive = filter.getValue();
            return () -> {
                ItemPage found = workspace.client().boxes().contents(box.id(), archive, page, PAGE_SIZE);
                return new PagedTable.Slice<>(
                        found.items(), found.page(), found.totalPages(), found.totalItems());
            };
        }, ItemRow::id, "item")
                .column("ID", 85, ItemRow::id)
                .column("Title", 180, ItemTables::title)
                .column("Qty", 45, row -> Integer.toString(row.quantity()))
                .onOpen(row -> workspace.showItem(row.id()));
        items.table().setPrefHeight(260);
        filter.setOnAction(event -> {
            contentsFilter = filter.getValue();
            items.firstPage();
        });

        Button open = Layouts.button("Open item", () -> workspace.showItem(items.selection().id()));
        Button move = Layouts.button("Move item…", () -> workspace.tasks().run(
                () -> workspace.client().items().get(items.selection().id()),
                item -> ItemForms.move(workspace, item, box.name() + " (" + box.id() + ")",
                        moved -> changed(box.id()))));
        open.disableProperty().bind(items.table().getSelectionModel().selectedItemProperty().isNull());
        move.disableProperty().bind(items.table().getSelectionModel().selectedItemProperty().isNull());

        FlowPane selectionActions = Layouts.toolbar(open);
        VBox card = Layouts.card(Layouts.row(Layouts.heading("Contents"), Layouts.spacer(), filter),
                items.view(), selectionActions);
        if (workspace.canWrite()) {
            selectionActions.getChildren().add(move);
            card.getChildren().add(Layouts.toolbar(
                    Layouts.button("New item in this box", () -> ItemForms.create(workspace,
                            Placement.inBox(box.id()), box.name() + " (" + box.id() + ")",
                            item -> changed(box.id()))),
                    Layouts.button("Put an existing item here…", () -> putHere(box))));
        }
        items.firstPage();
        return card;
    }

    private void putHere(Box box) {
        ItemPicker.show(workspace, workspace.window(), row -> workspace.tasks().run(
                () -> workspace.client().items().move(row.id(), Placement.inBox(box.id())),
                moved -> {
                    workspace.notify("Moved " + moved.id() + " into " + box.id());
                    changed(box.id());
                }));
    }

    private void delete(Box box) {
        Dialogs.confirm(workspace.window(),
                "Delete the box \"" + box.name() + "\" (" + box.id() + ")? Only an empty box can be "
                        + "deleted. Its ID is not used again.",
                "Delete",
                () -> workspace.tasks().act(() -> workspace.client().boxes().delete(box.id()), () -> {
                    workspace.notify("Deleted " + box.id());
                    detail.clear();
                    forgetShown();
                }));
    }

    private void forgetShown() {
        shown = null;
        table.reload();
    }
}
