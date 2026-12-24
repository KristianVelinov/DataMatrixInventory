package com.inventory.desktop.ui;

import javafx.animation.PauseTransition;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.util.Duration;
import javafx.util.StringConverter;
import java.util.List;
import java.util.function.Function;

/** Input controls used in several places. */
public final class Fields {

    private Fields() {
    }

    public static TextField text(String prompt, double width) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        field.setPrefWidth(width);
        return field;
    }

    /** Calls back shortly after the user stops typing, and at once on Enter. */
    public static void onSearch(TextField field, Runnable search) {
        PauseTransition pause = new PauseTransition(Duration.millis(350));
        pause.setOnFinished(event -> search.run());
        field.textProperty().addListener((property, before, after) -> pause.playFromStart());
        field.setOnAction(event -> {
            pause.stop();
            search.run();
        });
    }

    /** A drop-down list showing each value by the given name. */
    public static <T> ComboBox<T> choice(List<T> values, T selected, Function<T, String> name) {
        ComboBox<T> box = new ComboBox<>();
        box.getItems().setAll(values);
        box.setConverter(new StringConverter<T>() {
            @Override
            public String toString(T value) {
                return value == null ? "" : name.apply(value);
            }

            @Override
            public T fromString(String text) {
                return null;
            }
        });
        box.setValue(selected);
        return box;
    }
}
