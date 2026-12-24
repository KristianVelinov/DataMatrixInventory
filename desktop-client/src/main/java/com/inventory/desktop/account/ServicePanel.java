package com.inventory.desktop.account;

import com.inventory.client.model.ServiceStatus;
import com.inventory.desktop.ui.Layouts;
import java.util.List;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Whether each of the services can be reached. */
public final class ServicePanel extends VBox {

    public ServicePanel() {
        super(6);
    }

    public void checking() {
        getChildren().setAll(Layouts.hint("Checking…"));
    }

    public void show(List<ServiceStatus> services) {
        getChildren().clear();
        for (ServiceStatus service : services) {
            Label state = new Label(service.up() ? "● Up" : "● Down");
            state.getStyleClass().add(service.up() ? "up" : "down");
            state.setMinWidth(60);
            Label name = new Label(service.name() + "  " + service.address());
            name.setWrapText(true);
            getChildren().add(Layouts.row(state, name));
            if (service.problem() != null) {
                getChildren().add(Layouts.hint(service.problem()));
            }
        }
    }
}
