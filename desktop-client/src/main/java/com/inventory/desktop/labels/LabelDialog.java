package com.inventory.desktop.labels;

import com.inventory.client.model.LabelFormat;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.ui.Dialogs;
import com.inventory.desktop.ui.Fields;
import com.inventory.desktop.ui.InputException;
import com.inventory.desktop.ui.Latest;
import com.inventory.desktop.ui.Layouts;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.function.BooleanSupplier;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;

/** Preview of a printable label, saved as SVG, PDF or PNG. */
public final class LabelDialog {

    private final Workspace workspace;
    private final String id;
    private final Dialog<ButtonType> dialog = new Dialog<>();
    private final ComboBox<String> size =
            Fields.choice(List.of("0.25", "0.5", "0.75", "1.0", "1.5", "2.0", "3.0"), "1.0", mm -> mm + " mm");
    private final CheckBox caption = new CheckBox("Print the ID under the code (SVG and PDF)");
    private final ImageView preview = new ImageView();
    private final Label status = Layouts.hint("");
    private final Latest latest = new Latest();

    private LabelDialog(Workspace workspace, String id) {
        this.workspace = workspace;
        this.id = id;
    }

    /** @param name what the record is called, or {@code null} */
    public static void show(Workspace workspace, String id, String name) {
        new LabelDialog(workspace, id).open(name);
    }

    private void open(String name) {
        Dialogs.prepare(dialog, workspace.window(), "Label " + id);
        dialog.initModality(Modality.WINDOW_MODAL);

        // The size field accepts any value the server allows, not only the suggested ones.
        size.setEditable(true);
        size.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(String value) {
                return value;
            }

            @Override
            public String fromString(String text) {
                return text;
            }
        });
        size.setPrefWidth(90);
        size.setValue("1.0");
        size.valueProperty().addListener((property, before, after) -> loadPreview());
        caption.setSelected(true);

        preview.setPreserveRatio(true);
        preview.setSmooth(false);
        preview.setFitWidth(220);
        preview.setFitHeight(240);
        StackPane frame = new StackPane(preview);
        frame.getStyleClass().add("label-preview");
        frame.setMinSize(280, 280);

        VBox content = new VBox(12,
                Layouts.heading(name == null ? id : name),
                frame,
                status,
                Layouts.row(new Label("Width of one square"), size),
                caption,
                Layouts.row(new Label("Save as"),
                        Layouts.button("SVG…", () -> save(LabelFormat.SVG)),
                        Layouts.button("PDF…", () -> save(LabelFormat.PDF)),
                        Layouts.button("PNG…", () -> save(LabelFormat.PNG))));
        content.setAlignment(Pos.TOP_LEFT);
        content.setPrefWidth(340);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.show();
        loadPreview();
    }

    private void loadPreview() {
        double moduleMm;
        try {
            moduleMm = moduleMm();
        } catch (InputException invalid) {
            status.setText(invalid.getMessage());
            return;
        }
        BooleanSupplier current = latest.next();
        status.setText("Drawing…");
        workspace.tasks().run(
                () -> workspace.client().labels().render(id, LabelFormat.PNG, moduleMm, false),
                png -> {
                    if (current.getAsBoolean()) {
                        preview.setImage(new Image(new ByteArrayInputStream(png)));
                        status.setText("The preview is scaled to fit this window.");
                    }
                },
                error -> {
                    if (current.getAsBoolean()) {
                        preview.setImage(null);
                        status.setText(com.inventory.desktop.ui.Format.message(error));
                    }
                    return true;
                });
    }

    private double moduleMm() {
        String text = size.getEditor().getText().strip().replace("mm", "").strip().replace(',', '.');
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new InputException("moduleMm", "The width must be a number such as 0.5");
        }
    }

    private void save(LabelFormat format) {
        double moduleMm;
        try {
            moduleMm = moduleMm();
        } catch (InputException invalid) {
            status.setText(invalid.getMessage());
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save label");
        chooser.setInitialFileName(id + "." + format.extension());
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                format.name() + " file", "*." + format.extension()));
        File target = chooser.showSaveDialog(dialog.getDialogPane().getScene().getWindow());
        if (target == null) {
            return;
        }
        boolean withCaption = caption.isSelected();
        workspace.tasks().act(
                () -> Files.write(target.toPath(),
                        workspace.client().labels().render(id, format, moduleMm, withCaption)),
                () -> status.setText("Saved " + target.getName()));
    }
}
