package com.inventory.desktop.boxes;

import com.inventory.client.model.Box;
import com.inventory.client.model.BoxInput;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.ui.FormDialog;
import java.util.function.Consumer;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

/** The forms that create, edit and move boxes. */
final class BoxForms {

    private BoxForms() {
    }

    static void create(Workspace workspace, Consumer<Box> saved) {
        FormDialog form = new FormDialog(workspace.window(), "New box", "Create box");
        TextField name = form.text("name", "Name *", null);
        TextArea description = form.area("description", "Description", null);
        TextField location = form.text("location", "Location", null);
        form.show(workspace.tasks(), () -> {
            BoxInput input = new BoxInput(name.getText(), description.getText(), location.getText());
            return () -> workspace.client().boxes().create(input);
        }, box -> {
            workspace.notify("Created " + box.id() + ". Its label is ready.");
            saved.accept(box);
        });
    }

    /** @param reload opens the form again with the box as it is now */
    static void edit(Workspace workspace, Box box, Consumer<Box> saved, Runnable reload) {
        FormDialog form = new FormDialog(workspace.window(), "Edit " + box.id(), "Save");
        form.onConflict(reload);
        TextField name = form.text("name", "Name *", box.name());
        TextArea description = form.area("description", "Description", box.description());
        TextField location = form.text("location", "Location", box.location());
        form.show(workspace.tasks(), () -> {
            BoxInput input = new BoxInput(name.getText(), description.getText(), location.getText());
            return () -> workspace.client().boxes().update(box.id(), box.version(), input);
        }, changed -> {
            workspace.notify("Saved " + changed.id());
            saved.accept(changed);
        });
    }

    static void move(Workspace workspace, Box box, Consumer<Box> saved) {
        FormDialog form = new FormDialog(workspace.window(), "Move " + box.id(), "Move");
        form.note("Everything in the box moves with it. Leave empty if the location is not known.");
        TextField location = form.text("location", "New location", box.location());
        form.show(workspace.tasks(), () -> {
            String where = location.getText();
            return () -> workspace.client().boxes().move(box.id(), where);
        }, moved -> {
            workspace.notify("Moved " + moved.id());
            saved.accept(moved);
        });
    }
}
