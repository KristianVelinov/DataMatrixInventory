package com.inventory.desktop.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.layout.Region;
import javafx.stage.Window;

/** Short messages and questions. */
public final class Dialogs {

    private Dialogs() {
    }

    public static void error(Window owner, String message) {
        show(new Alert(AlertType.ERROR), owner, "That did not work", message);
    }

    public static void info(Window owner, String title, String message) {
        show(new Alert(AlertType.INFORMATION), owner, title, message);
    }

    /** Runs the action if the user presses the button naming it. */
    public static void confirm(Window owner, String question, String action, Runnable confirmed) {
        ButtonType yes = new ButtonType(action, ButtonData.OK_DONE);
        Alert alert = new Alert(AlertType.CONFIRMATION, question, yes, ButtonType.CANCEL);
        prepare(alert, owner, action);
        alert.setHeaderText(null);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        alert.getDialogPane().setPrefWidth(460);
        alert.showAndWait().filter(yes::equals).ifPresent(button -> confirmed.run());
    }

    /** Gives a dialog the application's owner window and style. */
    public static void prepare(Dialog<?> dialog, Window owner, String title) {
        dialog.initOwner(owner);
        dialog.setTitle(title);
        if (owner != null && owner.getScene() != null) {
            dialog.getDialogPane().getStylesheets().setAll(owner.getScene().getStylesheets());
        }
    }

    private static void show(Alert alert, Window owner, String title, String message) {
        prepare(alert, owner, title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        // Long explanations must not be cut off.
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        alert.showAndWait();
    }
}
