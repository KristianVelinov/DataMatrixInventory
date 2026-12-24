package com.inventory.desktop.scan;

import com.inventory.client.model.FoundRecord;
import com.inventory.client.model.RefreshReport;
import com.inventory.client.model.ScanResult;
import com.inventory.client.model.Sticker;
import com.inventory.desktop.Screen;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.labels.LabelDialog;
import com.inventory.desktop.ui.Dialogs;
import com.inventory.desktop.ui.FormDialog;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.InputException;
import com.inventory.desktop.ui.Layouts;
import com.inventory.desktop.ui.Tables;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.Callable;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/**
 * Scanning, and the sticker file that stands in for the physical stickers until there is a
 * hardware scanner.
 */
public final class ScanScreen implements Screen {

    private static final long RAW_FILE_LIMIT = 64 * 1024;

    private final Workspace workspace;
    private final Node view;
    private final VBox result = Layouts.card(Layouts.hint("The result of a scan appears here."));
    private final TextField position = new TextField();
    private final TextArea raw = new TextArea();
    private final TableView<Sticker> stickers = new TableView<>();

    public ScanScreen(Workspace workspace) {
        this.workspace = workspace;
        SplitPane split = new SplitPane(Layouts.scroll(scanning()), stickerFile());
        split.setDividerPositions(0.45);
        this.view = split;
    }

    @Override
    public String title() {
        return "Scan";
    }

    @Override
    public Node view() {
        return view;
    }

    @Override
    public void refresh() {
        workspace.tasks().run(() -> workspace.client().scanner().stickers(), this::showStickers, error -> {
            stickers.getItems().clear();
            stickers.setPlaceholder(Layouts.hint(Format.message(error)));
            return false;
        });
    }

    private Node scanning() {
        Button next = Layouts.primary("Scan next sticker",
                () -> scan(() -> workspace.client().scanner().scanNext()));
        next.setMaxWidth(Double.MAX_VALUE);
        next.getStyleClass().add("large");

        position.setPromptText("Position");
        position.setPrefWidth(90);
        position.setOnAction(event -> scanPosition());
        VBox card = Layouts.card(
                Layouts.heading("Scan"),
                next,
                Layouts.row(position, Layouts.button("Scan this position", this::scanPosition)));

        raw.setPromptText("12 rows of 12, or 10 rows of 10, using 0 and 1");
        raw.setPrefRowCount(12);
        raw.getStyleClass().add("bits");
        VBox rawContent = new VBox(8,
                Layouts.hint("The bits exactly as a scanner would deliver them."),
                raw,
                Layouts.toolbar(
                        Layouts.button("Load from file…", this::loadRaw),
                        Layouts.button("Decode", () -> {
                            String bits = raw.getText();
                            scan(() -> workspace.client().scanner().scanRaw(bits));
                        })));
        TitledPane rawPane = new TitledPane("Decode raw bit data", rawContent);
        rawPane.setExpanded(false);

        VBox column = new VBox(12, card, result, rawPane);
        column.getStyleClass().add("list-side");
        return column;
    }

    private Node stickerFile() {
        stickers.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        stickers.getColumns().add(Tables.column("Position", 60, s -> Integer.toString(s.position())));
        stickers.getColumns().add(Tables.column("ID", 100, s -> s.id() == null ? "unreadable" : s.id()));
        stickers.getColumns().add(Tables.column("Notes", 200, ScanScreen::notes));
        stickers.setPlaceholder(Layouts.hint("There are no stickers for this group."));
        stickers.setRowFactory(table -> {
            TableRow<Sticker> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (!row.isEmpty() && event.getClickCount() == 2) {
                    scanAt(row.getItem().position());
                }
            });
            return row;
        });

        Button scan = Layouts.button("Scan", () -> scanAt(selected().position()));
        Button open = Layouts.button("Open record", () -> openRecord(selected().id()));
        Button label = Layouts.button("Label…", () -> LabelDialog.show(workspace, selected().id(), null));
        Button remove = Layouts.danger("Remove sticker", () -> remove(selected().id()));
        var selection = stickers.getSelectionModel().selectedItemProperty();
        scan.disableProperty().bind(selection.isNull());
        for (Button needsId : List.of(open, label, remove)) {
            needsId.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(
                    () -> selection.get() == null || selection.get().id() == null, selection));
        }

        var rowActions = Layouts.toolbar(scan, open, label);
        VBox column = new VBox(10,
                Layouts.heading("Sticker file"),
                Layouts.hint("Double-click a sticker to scan it. A sticker is added automatically when "
                        + "an item or box is created."),
                stickers,
                rowActions);
        if (workspace.canWrite()) {
            rowActions.getChildren().add(remove);
            column.getChildren().add(Layouts.toolbar(
                    Layouts.button("Add sticker…", this::add),
                    Layouts.button("Refresh from database", this::synchronise)));
        }
        VBox.setVgrow(stickers, Priority.ALWAYS);
        column.getStyleClass().add("detail");
        column.setMinWidth(360);
        return column;
    }

    private static String notes(Sticker sticker) {
        if (sticker.problem() != null) {
            return sticker.problem();
        }
        return sticker.correctedCodewords() > 0
                ? "Damaged, repaired " + sticker.correctedCodewords() + " codeword(s)"
                : "";
    }

    private Sticker selected() {
        return stickers.getSelectionModel().getSelectedItem();
    }

    private void showStickers(List<Sticker> found) {
        Sticker before = selected();
        stickers.getSelectionModel().clearSelection();
        stickers.setPlaceholder(Layouts.hint("There are no stickers for this group."));
        stickers.getItems().setAll(found);
        if (before != null && before.id() != null) {
            found.stream()
                    .filter(sticker -> before.id().equals(sticker.id()))
                    .findFirst()
                    .ifPresent(stickers.getSelectionModel()::select);
        }
    }

    private void scanPosition() {
        try {
            scanAt(Integer.parseInt(position.getText().strip()));
        } catch (NumberFormatException e) {
            Dialogs.error(workspace.window(), "The position must be a whole number, counting from 1.");
        }
    }

    private void scanAt(int where) {
        scan(() -> workspace.client().scanner().scanAt(where));
    }

    private void scan(Callable<ScanResult> request) {
        workspace.tasks().run(request, this::showResult, error -> {
            result.getChildren().setAll(Layouts.heading("Not read"), Layouts.hint(Format.message(error)));
            return true;
        });
    }

    private void showResult(ScanResult scan) {
        FoundRecord record = scan.record();
        Label status = Layouts.heading(switch (scan.status()) {
            case FOUND -> "Found";
            case UNKNOWN_ID -> "Your group has no record with this ID";
            case INVENTORY_UNAVAILABLE -> "Read, but the inventory service did not answer";
        });
        result.getChildren().setAll(status, Layouts.title(scan.id()));
        if (record != null && record.item() != null) {
            result.getChildren().add(new Label("Item: " + record.item().title()
                    + (record.item().archived() ? " (archived)" : "")));
        } else if (record != null && record.box() != null) {
            result.getChildren().add(new Label("Box: " + record.box().name()
                    + " · items in it: " + record.box().itemCount()));
        }
        result.getChildren().add(Layouts.facts(
                "Position", scan.position() == null ? "raw data" : scan.position().toString(),
                "Repaired codewords", Integer.toString(scan.correctedCodewords()),
                "Rotation", scan.rotation() + "°"));
        if (scan.status() == ScanResult.Status.FOUND) {
            result.getChildren().add(Layouts.primary("Open record", () -> openRecord(scan.id())));
        }
    }

    private void openRecord(String id) {
        workspace.tasks().run(() -> workspace.client().records().find(id), record -> {
            if (record.box() != null) {
                workspace.showBox(record.id());
            } else {
                workspace.showItem(record.id());
            }
        });
    }

    private void loadRaw() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("File with bit data");
        File file = chooser.showOpenDialog(workspace.window());
        if (file == null) {
            return;
        }
        workspace.tasks().run(() -> {
            if (Files.size(file.toPath()) > RAW_FILE_LIMIT) {
                throw new IOException("This file is too large to hold a single symbol.");
            }
            return Files.readString(file.toPath(), StandardCharsets.UTF_8);
        }, raw::setText);
    }

    private void add() {
        workspace.tasks().run(() -> workspace.client().labels().ids(), ids -> {
            List<String> present = stickers.getItems().stream().map(Sticker::id).toList();
            ComboBox<String> id = new ComboBox<>();
            id.setEditable(true);
            id.setMaxWidth(Double.MAX_VALUE);
            ids.stream().filter(candidate -> !present.contains(candidate)).forEach(id.getItems()::add);
            int missing = id.getItems().size();
            if (missing > 0) {
                id.getSelectionModel().selectFirst();
            }

            FormDialog form = new FormDialog(workspace.window(), "Add a sticker", "Add");
            form.note(switch (missing) {
                case 0 -> "Every item and box already has a sticker.";
                case 1 -> "One record has no sticker.";
                default -> missing + " records have no sticker. Choose one or type an ID.";
            });
            form.add("id", "ID", id);
            form.show(workspace.tasks(), () -> {
                String chosen = id.getEditor().getText().strip();
                if (chosen.isEmpty()) {
                    throw new InputException("id", "Choose an ID");
                }
                return () -> {
                    boolean added = workspace.client().scanner().addSticker(chosen);
                    return added ? "Added a sticker for " + chosen : chosen + " already has a sticker";
                };
            }, message -> {
                workspace.notify(message);
                refresh();
            });
        });
    }

    private void remove(String id) {
        Dialogs.confirm(workspace.window(),
                "Remove the sticker of " + id + " from the file? The record itself stays.",
                "Remove",
                () -> workspace.tasks().run(() -> workspace.client().scanner().removeSticker(id), removed -> {
                    workspace.notify(removed ? "Removed the sticker of " + id : id + " had no sticker");
                    refresh();
                }));
    }

    private void synchronise() {
        workspace.tasks().run(() -> workspace.client().labels().refresh(), report -> {
            Dialogs.info(workspace.window(), "Stickers refreshed", summary(report));
            refresh();
        });
    }

    private static String summary(RefreshReport report) {
        StringBuilder text = new StringBuilder()
                .append("Records that need a sticker: ").append(report.total()).append('\n')
                .append("Added: ").append(list(report.added())).append('\n')
                .append("Removed: ").append(list(report.removed()));
        if (report.unreadableRemoved() > 0) {
            text.append("\nUnreadable stickers removed: ").append(report.unreadableRemoved());
        }
        if (report.duplicatesRemoved() > 0) {
            text.append("\nDuplicate stickers removed: ").append(report.duplicatesRemoved());
        }
        return text.toString();
    }

    private static String list(List<String> ids) {
        if (ids.isEmpty()) {
            return "none";
        }
        return ids.size() <= 10
                ? String.join(", ", ids)
                : String.join(", ", ids.subList(0, 10)) + " and " + (ids.size() - 10) + " more";
    }
}
