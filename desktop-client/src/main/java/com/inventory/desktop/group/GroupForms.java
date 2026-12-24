package com.inventory.desktop.group;

import com.inventory.client.model.Group;
import com.inventory.desktop.AccountSession;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.ui.FormDialog;
import javafx.scene.control.TextField;

/** The forms that create, join and rename groups. */
final class GroupForms {

    private GroupForms() {
    }

    static void create(Workspace workspace, AccountSession account) {
        FormDialog form = new FormDialog(workspace.window(), "New group", "Create group");
        form.note("A group shares its items, boxes and documents: a family, a school, a lab…");
        TextField name = form.text("name", "Name", null);
        form.show(workspace.tasks(), () -> {
            String chosen = name.getText();
            return () -> workspace.client().groups().create(chosen);
        }, group -> joined(workspace, account, group, "Created "));
    }

    static void join(Workspace workspace, AccountSession account) {
        FormDialog form = new FormDialog(workspace.window(), "Join a group", "Join");
        form.note("Ask an owner of the group for its invite code.");
        TextField code = form.text("inviteCode", "Invite code", null);
        form.show(workspace.tasks(), () -> {
            String typed = code.getText().strip();
            return () -> workspace.client().groups().join(typed);
        }, group -> joined(workspace, account, group, "Joined "));
    }

    static void rename(Workspace workspace, AccountSession account, Group group) {
        FormDialog form = new FormDialog(workspace.window(), "Rename group", "Rename");
        TextField name = form.text("name", "Name", group.name());
        form.show(workspace.tasks(), () -> {
            String chosen = name.getText();
            return () -> workspace.client().groups().rename(group.id(), chosen);
        }, renamed -> {
            workspace.notify("Renamed to " + renamed.name());
            account.reloadGroups(renamed.id());
        });
    }

    private static void joined(Workspace workspace, AccountSession account, Group group, String verb) {
        workspace.notify(verb + group.name());
        account.reloadGroups(group.id());
    }
}
