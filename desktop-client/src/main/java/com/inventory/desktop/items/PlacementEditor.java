package com.inventory.desktop.items;

import com.inventory.client.model.Placement;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.shared.BoxPicker;
import com.inventory.desktop.ui.Fields;
import com.inventory.desktop.ui.InputException;
import com.inventory.desktop.ui.Layouts;
import java.util.List;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Saying where an item is: nowhere recorded, in a box, or on its own somewhere. */
final class PlacementEditor extends VBox {

    private enum Kind {
        NOWHERE("Not recorded"),
        BOX("In a box"),
        LOCATION("At a location");

        private final String text;

        Kind(String text) {
            this.text = text;
        }
    }

    private final ComboBox<Kind> kind;
    private final TextField location = new TextField();
    private final Label boxName = new Label();
    private final HBox boxRow;
    private String boxId;

    /** @param boxLabel what to call the box of {@code current}, if it is in one */
    PlacementEditor(Workspace workspace, Placement current, String boxLabel) {
        super(6);
        Placement start = current == null ? Placement.NOWHERE : current;
        Kind initial = start.boxId() != null ? Kind.BOX
                : start.location() != null ? Kind.LOCATION : Kind.NOWHERE;
        kind = Fields.choice(List.of(Kind.values()), initial, value -> value.text);
        kind.setMaxWidth(Double.MAX_VALUE);
        location.setPromptText("e.g. Top shelf in the workshop");
        location.setText(start.location() == null ? "" : start.location());
        boxId = start.boxId();
        boxName.setText(boxId == null ? "No box chosen" : boxLabel == null ? boxId : boxLabel);
        boxRow = Layouts.row(
                Layouts.button("Choose box…", () -> BoxPicker.show(workspace, getScene().getWindow(), box -> {
                    boxId = box.id();
                    boxName.setText(box.name() + " (" + box.id() + ")");
                })),
                boxName);
        getChildren().addAll(kind, boxRow, location);
        kind.valueProperty().addListener((property, before, after) -> arrange());
        arrange();
    }

    Placement placement() {
        return switch (kind.getValue()) {
            case NOWHERE -> Placement.NOWHERE;
            case LOCATION -> Placement.at(location.getText());
            case BOX -> {
                if (boxId == null) {
                    throw new InputException("boxId", "Choose the box the item is in");
                }
                yield Placement.inBox(boxId);
            }
        };
    }

    private void arrange() {
        show(boxRow, kind.getValue() == Kind.BOX);
        show(location, kind.getValue() == Kind.LOCATION);
        if (getScene() != null) {
            getScene().getWindow().sizeToScene();
        }
    }

    private static void show(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
