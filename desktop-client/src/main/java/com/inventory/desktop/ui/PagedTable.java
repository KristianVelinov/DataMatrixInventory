package com.inventory.desktop.ui;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * A table fed page by page from a service.
 *
 * @param <T> one row
 */
public final class PagedTable<T> {

    /** One page as the server returned it. */
    public record Slice<T>(List<T> rows, int page, long totalPages, long total) {
    }

    private final Tasks tasks;
    private final IntFunction<Callable<Slice<T>>> loader;
    private final Function<T, Object> identity;
    private final String noun;

    private final TableView<T> table = new TableView<>();
    private final Button previous = Layouts.button("‹ Previous", () -> turn(-1));
    private final Button next = Layouts.button("Next ›", () -> turn(1));
    private final Label position = Layouts.hint("");
    private final VBox view;
    private final Latest latest = new Latest();

    private Consumer<T> selected = row -> { };
    private Consumer<T> opened = row -> { };
    private int page;
    private boolean reselecting;

    /**
     * @param loader   asks for a page; called on the interface thread, so it can read filter
     *                 fields, and the request it returns runs in the background
     * @param identity what makes two rows the same record
     * @param noun     what the rows are, e.g. {@code item}
     */
    public PagedTable(
            Tasks tasks, IntFunction<Callable<Slice<T>>> loader, Function<T, Object> identity, String noun) {
        this.tasks = tasks;
        this.loader = loader;
        this.identity = identity;
        this.noun = noun;

        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Nothing to show"));
        table.getSelectionModel().selectedItemProperty().addListener((property, before, row) -> {
            if (row != null && !reselecting) {
                selected.accept(row);
            }
        });
        table.setRowFactory(ignored -> {
            TableRow<T> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (!row.isEmpty() && event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
                    opened.accept(row.getItem());
                }
            });
            return row;
        });
        table.setOnKeyPressed(event -> {
            T row = table.getSelectionModel().getSelectedItem();
            if (row != null && event.getCode() == KeyCode.ENTER) {
                opened.accept(row);
            }
        });

        HBox pager = Layouts.row(position, Layouts.spacer(), previous, next);
        view = new VBox(6, table, pager);
        VBox.setVgrow(table, Priority.ALWAYS);
        previous.setDisable(true);
        next.setDisable(true);
    }

    /** @param width relative to the other columns */
    public PagedTable<T> column(String title, double width, Function<T, String> text) {
        table.getColumns().add(Tables.column(title, width, text));
        return this;
    }

    public PagedTable<T> onSelect(Consumer<T> action) {
        this.selected = action;
        return this;
    }

    /** Double click or Enter. */
    public PagedTable<T> onOpen(Consumer<T> action) {
        this.opened = action;
        return this;
    }

    public VBox view() {
        return view;
    }

    public T selection() {
        return table.getSelectionModel().getSelectedItem();
    }

    public TableView<T> table() {
        return table;
    }

    /** For a changed search or filter. */
    public void firstPage() {
        page = 0;
        reload();
    }

    /** Loads the current page again, keeping the selected row selected. */
    public void reload() {
        Callable<Slice<T>> request;
        try {
            request = loader.apply(page);
        } catch (InputException invalid) {
            position.setText(invalid.getMessage());
            return;
        }
        BooleanSupplier current = latest.next();
        tasks.run(request, slice -> {
            if (current.getAsBoolean()) {
                show(slice);
            }
        }, error -> {
            if (!current.getAsBoolean()) {
                return true;
            }
            table.getItems().clear();
            position.setText(Format.message(error));
            return false;
        });
    }

    private void show(Slice<T> slice) {
        // The last row of the last page was removed: step back.
        if (slice.rows().isEmpty() && slice.total() > 0 && page > 0) {
            page = (int) Math.max(0, slice.totalPages() - 1);
            reload();
            return;
        }
        T before = table.getSelectionModel().getSelectedItem();
        reselecting = true;
        table.getSelectionModel().clearSelection();
        table.getItems().setAll(slice.rows());
        if (before != null) {
            slice.rows().stream()
                    .filter(row -> identity.apply(row).equals(identity.apply(before)))
                    .findFirst()
                    .ifPresent(table.getSelectionModel()::select);
        }
        reselecting = false;
        String count = slice.total() + " " + noun + (slice.total() == 1 ? "" : noun.endsWith("x") ? "es" : "s");
        position.setText(slice.totalPages() > 1
                ? count + " · page " + (slice.page() + 1) + " of " + slice.totalPages()
                : count);
        previous.setDisable(slice.page() <= 0);
        next.setDisable(slice.page() + 1 >= slice.totalPages());
    }

    private void turn(int direction) {
        page = Math.max(0, page + direction);
        table.getSelectionModel().clearSelection();
        reload();
    }
}
