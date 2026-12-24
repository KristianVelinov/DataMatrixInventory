package com.inventory.desktop.ui;

import java.util.concurrent.Callable;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextField;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Window;

/**
 * Choosing one record by searching for it.
 *
 * @param <T> what is chosen
 */
public final class PickerDialog<T> {

    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final TextField search = Fields.text("Search…", 300);
    private final PagedTable<T> table;

    /** @param find gives the request for a search text and a page number */
    public PickerDialog(
            Tasks tasks,
            Window owner,
            String title,
            String noun,
            BiFunction<String, Integer, Callable<PagedTable.Slice<T>>> find,
            java.util.function.Function<T, Object> identity) {
        Dialogs.prepare(dialog, owner, title);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setResizable(true);
        table = new PagedTable<>(tasks, page -> find.apply(search.getText(), page), identity, noun);
    }

    public PagedTable<T> table() {
        return table;
    }

    public void show(Consumer<T> chosen) {
        ButtonType choose = new ButtonType("Choose", ButtonData.OK_DONE);
        VBox content = new VBox(8, search, table.view());
        VBox.setVgrow(table.view(), Priority.ALWAYS);
        content.setPrefSize(620, 420);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().addAll(choose, ButtonType.CANCEL);

        Consumer<T> finish = row -> {
            dialog.setResult(ButtonType.OK);
            dialog.close();
            chosen.accept(row);
        };
        table.onOpen(finish);
        javafx.scene.Node button = dialog.getDialogPane().lookupButton(choose);
        button.getStyleClass().add("primary");
        button.disableProperty().bind(table.table().getSelectionModel().selectedItemProperty().isNull());
        button.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            finish.accept(table.selection());
        });
        Fields.onSearch(search, table::firstPage);
        dialog.setOnShown(event -> Platform.runLater(search::requestFocus));
        dialog.show();
        table.firstPage();
    }
}
