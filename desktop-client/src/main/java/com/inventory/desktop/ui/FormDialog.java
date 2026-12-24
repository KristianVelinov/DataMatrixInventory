package com.inventory.desktop.ui;

import com.inventory.client.ApiException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Window;

/**
 * A form in a dialog. It stays open until the server has accepted the input; what the server
 * refuses is explained below the fields, and the field concerned is marked. The form itself
 * checks no business rules.
 */
public final class FormDialog {

    private static final String INVALID = "invalid";

    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final GridPane grid = new GridPane();
    private final Label problem = new Label();
    private final Map<String, Node> fields = new HashMap<>();
    private final Map<String, String> names = new HashMap<>();
    private final ButtonType submit;
    private final ButtonType reload = new ButtonType("Reload", ButtonData.LEFT);
    private Runnable reloading;
    private Node first;
    private int rows;

    public FormDialog(Window owner, String title, String action) {
        submit = new ButtonType(action, ButtonData.OK_DONE);
        Dialogs.prepare(dialog, owner, title);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setResizable(true);

        grid.getStyleClass().add("form");
        ColumnConstraints labels = new ColumnConstraints();
        labels.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints controls = new ColumnConstraints();
        controls.setHgrow(Priority.ALWAYS);
        controls.setPrefWidth(340);
        grid.getColumnConstraints().addAll(labels, controls);

        problem.getStyleClass().add("problem");
        problem.setWrapText(true);
        problem.setMaxWidth(460);
        problem.setMinHeight(Region.USE_PREF_SIZE);
        problem.setVisible(false);
        problem.setManaged(false);

        ScrollPane scroll = Layouts.scroll(grid);
        // A tall form scrolls instead of leaving the screen. The height is taken from the laid out
        // form, because wrapped text is only measured correctly once the width is known.
        double tallest = Screen.getPrimary().getVisualBounds().getHeight() - 220;
        grid.heightProperty().addListener((property, before, height) -> {
            scroll.setPrefViewportHeight(Math.min(height.doubleValue(), tallest));
            Platform.runLater(this::fit);
        });
        dialog.getDialogPane().setContent(new VBox(10, scroll, problem));
        dialog.getDialogPane().getButtonTypes().addAll(submit, ButtonType.CANCEL);
    }

    /** @param key the name the server uses for the field */
    public <T extends Node> T add(String key, String label, T control) {
        Label name = new Label(label);
        name.setLabelFor(control);
        grid.addRow(rows++, name, control);
        if (key != null) {
            fields.put(key, control);
            names.put(key, label.replace("*", "").strip());
        }
        if (first == null) {
            first = control;
        }
        return control;
    }

    public TextField text(String key, String label, String value) {
        return add(key, label, new TextField(Format.text(value)));
    }

    public TextArea area(String key, String label, String value) {
        TextArea area = new TextArea(Format.text(value));
        area.setPrefRowCount(3);
        area.setWrapText(true);
        return add(key, label, area);
    }

    public PasswordField password(String key, String label) {
        return add(key, label, new PasswordField());
    }

    public void section(String title) {
        grid.add(Layouts.heading(title), 0, rows++, 2, 1);
    }

    public void note(String text) {
        grid.add(Layouts.hint(text), 0, rows++, 2, 1);
    }

    /** Offered when the record was changed by someone else meanwhile. */
    public FormDialog onConflict(Runnable action) {
        this.reloading = action;
        return this;
    }

    /**
     * Shows the dialog.
     *
     * @param request reads the fields and returns the request to send; it may throw
     *                {@link InputException}
     * @param done    receives the result once the dialog has closed
     */
    public <T> void show(Tasks tasks, Supplier<Callable<T>> request, Consumer<T> done) {
        Button button = (Button) dialog.getDialogPane().lookupButton(submit);
        button.getStyleClass().add("primary");
        button.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            clearProblem();
            Callable<T> call;
            try {
                call = request.get();
            } catch (InputException invalid) {
                explain(invalid.field(), invalid.getMessage());
                return;
            }
            button.setDisable(true);
            tasks.run(call, result -> {
                close();
                done.accept(result);
            }, error -> {
                if (!dialog.isShowing()) {
                    // Closed while waiting: report it like any other failure.
                    return false;
                }
                button.setDisable(false);
                if (error instanceof ApiException api) {
                    explain(api.field(), api.getMessage());
                    if (api.isConflict() && reloading != null) {
                        offerReload();
                    }
                } else {
                    explain(null, Format.message(error));
                }
                return true;
            });
        });
        dialog.setOnShown(event -> {
            if (first != null) {
                Platform.runLater(first::requestFocus);
            }
        });
        dialog.show();
    }

    public void close() {
        dialog.setResult(ButtonType.CANCEL);
        dialog.close();
    }

    private void offerReload() {
        if (!dialog.getDialogPane().getButtonTypes().contains(reload)) {
            dialog.getDialogPane().getButtonTypes().add(reload);
            dialog.getDialogPane().lookupButton(reload).addEventFilter(ActionEvent.ACTION, event -> {
                event.consume();
                close();
                reloading.run();
            });
        }
    }

    private void explain(String field, String message) {
        Node control = field == null ? null : fields.get(field);
        if (control != null) {
            control.getStyleClass().add(INVALID);
            control.requestFocus();
        }
        // The server calls the field by its JSON name; the user knows it by its label.
        String name = field == null ? null : names.get(field);
        problem.setText(name != null && message.startsWith(field + " ")
                ? name + ": " + message.substring(field.length() + 1)
                : message);
        problem.setVisible(true);
        problem.setManaged(true);
        Platform.runLater(this::fit);
    }

    private void fit() {
        if (dialog.isShowing()) {
            dialog.getDialogPane().getScene().getWindow().sizeToScene();
        }
    }

    private void clearProblem() {
        fields.values().forEach(control -> control.getStyleClass().removeAll(INVALID));
        problem.setVisible(false);
        problem.setManaged(false);
    }
}
