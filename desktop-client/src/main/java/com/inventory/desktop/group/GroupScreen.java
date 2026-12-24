package com.inventory.desktop.group;

import com.inventory.client.model.Group;
import com.inventory.client.model.Member;
import com.inventory.client.model.Roles;
import com.inventory.desktop.AccountSession;
import com.inventory.desktop.Screen;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.ui.Dialogs;
import com.inventory.desktop.ui.Fields;
import com.inventory.desktop.ui.FormDialog;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.Layouts;
import com.inventory.desktop.ui.Tables;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.VBox;

/** The selected group and its members, and creating or joining groups. */
public final class GroupScreen implements Screen {

    private final Workspace workspace;
    private final AccountSession account;
    private final VBox content = new VBox(12);
    private final ScrollPane view = Layouts.scroll(content);

    public GroupScreen(Workspace workspace, AccountSession account) {
        this.workspace = workspace;
        this.account = account;
        content.getStyleClass().add("page");
    }

    @Override
    public String title() {
        return "Group";
    }

    @Override
    public Node view() {
        return view;
    }

    @Override
    public void refresh() {
        if (workspace.group() == null) {
            content.getChildren().setAll(
                    Layouts.title("Welcome, " + account.user().displayName()),
                    Layouts.hint("Items, boxes and documents belong to a group. Create one, or join an "
                            + "existing one with its invite code."),
                    otherGroups("Get started"));
            return;
        }
        workspace.tasks().run(() -> workspace.client().groups().get(workspace.group().id()), this::show);
    }

    private Node otherGroups(String heading) {
        return Layouts.card(Layouts.heading(heading), Layouts.toolbar(
                Layouts.button("Create a group…", () -> GroupForms.create(workspace, account)),
                Layouts.button("Join with a code…", () -> GroupForms.join(workspace, account))));
    }

    private void show(Group group) {
        boolean owner = Roles.canManage(group.role());
        List<Node> nodes = new ArrayList<>();
        nodes.add(new VBox(2, Layouts.title(group.name()),
                Layouts.hint("You are " + (owner ? "an owner" : "a " + Format.word(group.role()).toLowerCase())
                        + " · created " + Format.moment(group.createdAt()))));
        if (owner) {
            nodes.add(invitation(group));
        }
        nodes.add(members(group, owner));

        var actions = Layouts.toolbar();
        if (owner) {
            actions.getChildren().add(
                    Layouts.button("Rename…", () -> GroupForms.rename(workspace, account, group)));
        }
        actions.getChildren().add(Layouts.button("Leave group", () -> leave(group)));
        if (owner) {
            actions.getChildren().add(Layouts.danger("Delete group", () -> delete(group)));
        }
        nodes.add(Layouts.card(Layouts.heading("This group"), actions));
        nodes.add(otherGroups("Another group"));
        content.getChildren().setAll(nodes);
    }

    private Node invitation(Group group) {
        TextField code = new TextField(group.inviteCode());
        code.setEditable(false);
        code.setPrefColumnCount(22);
        code.getStyleClass().add("bits");
        return Layouts.card(
                Layouts.heading("Invite code"),
                Layouts.hint("Anyone with an account and this code can join as a member."),
                Layouts.toolbar(
                        code,
                        Layouts.button("Copy", () -> {
                            ClipboardContent copied = new ClipboardContent();
                            copied.putString(group.inviteCode());
                            Clipboard.getSystemClipboard().setContent(copied);
                            workspace.notify("Invite code copied");
                        }),
                        Layouts.button("New code", () -> Dialogs.confirm(workspace.window(),
                                "Replace the invite code? The old one stops working.",
                                "Replace",
                                () -> workspace.tasks().run(
                                        () -> workspace.client().groups().newInviteCode(group.id()),
                                        this::show)))));
    }

    private Node members(Group group, boolean owner) {
        TableView<Member> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.getColumns().add(Tables.column("Name", 180, member ->
                member.displayName() + (member.userId().equals(account.user().id()) ? " (you)" : "")));
        table.getColumns().add(Tables.column("Username", 140, Member::username));
        table.getColumns().add(Tables.column("Role", 90, member -> Format.word(member.role())));
        table.getColumns().add(Tables.column("Joined", 130, member -> Format.moment(member.joinedAt())));
        table.getItems().setAll(group.members());
        table.setPrefHeight(Math.min(360, 46 + 34 * group.members().size()));
        table.setMinHeight(120);
        VBox card = Layouts.card(Layouts.heading("Members"), table);
        if (owner) {
            Button role = Layouts.button("Change role…",
                    () -> changeRole(group, table.getSelectionModel().getSelectedItem()));
            Button remove = Layouts.danger("Remove from group",
                    () -> remove(group, table.getSelectionModel().getSelectedItem()));
            var selected = table.getSelectionModel().selectedItemProperty();
            role.disableProperty().bind(selected.isNull());
            // Leaving has its own button.
            remove.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(
                    () -> selected.get() == null || selected.get().userId().equals(account.user().id()),
                    selected));
            card.getChildren().add(Layouts.toolbar(role, remove));
        }
        return card;
    }

    private void changeRole(Group group, Member member) {
        FormDialog form = new FormDialog(workspace.window(), "Change role", "Change");
        form.note("Owners manage the group and its members. Members work with its items, boxes and "
                + "documents.");
        ComboBox<String> role = form.add("role", member.displayName(),
                Fields.choice(List.of(Roles.OWNER, Roles.MEMBER), member.role(), Format::word));
        form.show(workspace.tasks(), () -> {
            String chosen = role.getValue();
            return () -> workspace.client().groups().changeRole(group.id(), member.userId(), chosen);
        }, changed -> {
            workspace.notify("Changed the role of " + member.displayName());
            // The own role may have changed, which changes what is offered everywhere.
            account.reloadGroups(null);
            if (!member.userId().equals(account.user().id())) {
                show(changed);
            }
        });
    }

    private void remove(Group group, Member member) {
        Dialogs.confirm(workspace.window(),
                "Remove " + member.displayName() + " from \"" + group.name() + "\"? What they added stays "
                        + "in the group.",
                "Remove",
                () -> workspace.tasks().act(
                        () -> workspace.client().groups().removeMember(group.id(), member.userId()),
                        () -> {
                            workspace.notify("Removed " + member.displayName());
                            refresh();
                        }));
    }

    private void leave(Group group) {
        Dialogs.confirm(workspace.window(),
                "Leave \"" + group.name() + "\"? You will no longer see its items, boxes and documents.",
                "Leave",
                () -> workspace.tasks().act(
                        () -> workspace.client().groups().removeMember(group.id(), account.user().id()),
                        () -> {
                            workspace.notify("You left " + group.name());
                            account.reloadGroups(null);
                        }));
    }

    private void delete(Group group) {
        Dialogs.confirm(workspace.window(),
                "Delete \"" + group.name() + "\"? Only a group without items, boxes and documents can "
                        + "be deleted.",
                "Delete",
                () -> workspace.tasks().act(
                        () -> workspace.client().groups().delete(group.id()),
                        () -> {
                            workspace.notify("Deleted " + group.name());
                            account.reloadGroups(null);
                        }));
    }
}
