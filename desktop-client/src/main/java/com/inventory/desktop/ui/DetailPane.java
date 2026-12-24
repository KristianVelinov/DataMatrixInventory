package com.inventory.desktop.ui;

import com.inventory.client.ApiException;
import java.util.concurrent.Callable;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;

/** The right-hand side of a list screen: everything about the selected record. */
public final class DetailPane {

    private final VBox content = new VBox(12);
    private final ScrollPane view = Layouts.scroll(content);
    private final Tasks tasks;
    private final String placeholder;
    private final Latest latest = new Latest();
    private Runnable gone = () -> { };

    public DetailPane(Tasks tasks, String placeholder) {
        this.tasks = tasks;
        this.placeholder = placeholder;
        content.getStyleClass().add("detail");
        view.setMinWidth(340);
        clear();
    }

    /** What the screen does when the record it asks for turns out to have been deleted. */
    public DetailPane onGone(Runnable action) {
        this.gone = action;
        return this;
    }

    public ScrollPane view() {
        return view;
    }

    public void clear() {
        latest.next();
        content.getChildren().setAll(Layouts.hint(placeholder));
    }

    /** Fetches a record in the background and shows what {@code render} makes of it. */
    public <T> void load(Callable<T> request, Function<T, Node[]> render) {
        BooleanSupplier current = latest.next();
        tasks.run(request, result -> {
            if (current.getAsBoolean()) {
                content.getChildren().setAll(render.apply(result));
            }
        }, error -> {
            if (!current.getAsBoolean()) {
                return true;
            }
            // Another member may delete a record while it is on this screen: no cause for alarm.
            if (error instanceof ApiException api && api.isNotFound()) {
                content.getChildren().setAll(Layouts.hint("This record no longer exists."));
                gone.run();
                return true;
            }
            content.getChildren().setAll(Layouts.hint(Format.message(error)));
            return false;
        });
    }
}
