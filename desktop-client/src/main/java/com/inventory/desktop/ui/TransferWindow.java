package com.inventory.desktop.ui;

import com.inventory.client.Progress;
import java.util.concurrent.atomic.AtomicLong;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

/** Shows how far an upload or download has got. */
public final class TransferWindow {

    private final Stage stage = new Stage();
    private final ProgressBar bar = new ProgressBar(ProgressBar.INDETERMINATE_PROGRESS);
    private final Label detail = Layouts.hint("Starting…");
    private final AtomicLong lastShown = new AtomicLong();

    public TransferWindow(Window owner, String what) {
        bar.setPrefWidth(340);
        Label name = new Label(what);
        name.setWrapText(true);
        name.setMaxWidth(340);
        VBox content = new VBox(8, name, bar, detail);
        content.setPadding(new Insets(16));
        Scene scene = new Scene(content);
        if (owner.getScene() != null) {
            scene.getStylesheets().setAll(owner.getScene().getStylesheets());
        }
        stage.initOwner(owner);
        stage.setTitle("Transferring");
        stage.setResizable(false);
        stage.setScene(scene);
        stage.show();
    }

    /** Safe to use from any thread; updates the window a few times per second. */
    public Progress progress() {
        return (done, total) -> {
            long now = System.nanoTime();
            long before = lastShown.get();
            if (done != total && now - before < 100_000_000L || !lastShown.compareAndSet(before, now)) {
                return;
            }
            Platform.runLater(() -> {
                bar.setProgress(total > 0 ? (double) done / total : ProgressBar.INDETERMINATE_PROGRESS);
                detail.setText(Format.size(done) + (total > 0 ? " of " + Format.size(total) : ""));
                if (done == total) {
                    detail.setText("Finishing…");
                }
            });
        };
    }

    public void close() {
        stage.close();
    }
}
