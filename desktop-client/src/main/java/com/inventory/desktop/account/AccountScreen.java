package com.inventory.desktop.account;

import com.inventory.desktop.AccountSession;
import com.inventory.desktop.Screen;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.ui.FormDialog;
import com.inventory.desktop.ui.InputException;
import com.inventory.desktop.ui.Layouts;
import javafx.scene.Node;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/** The signed-in account and the state of the services. */
public final class AccountScreen implements Screen {

    private final Workspace workspace;
    private final AccountSession account;
    private final VBox content = new VBox(12);
    private final ScrollPane view = Layouts.scroll(content);
    private final ServicePanel services = new ServicePanel();

    public AccountScreen(Workspace workspace, AccountSession account) {
        this.workspace = workspace;
        this.account = account;
        content.getStyleClass().add("page");
    }

    @Override
    public String title() {
        return "Account";
    }

    @Override
    public Node view() {
        return view;
    }

    @Override
    public void refresh() {
        content.getChildren().setAll(
                new VBox(2, Layouts.title(account.user().displayName()),
                        Layouts.hint("Signed in as " + account.user().username())),
                Layouts.card(Layouts.heading("Account"), Layouts.toolbar(
                        Layouts.button("Change name…", this::rename),
                        Layouts.button("Change password…", this::changePassword),
                        Layouts.button("Sign out", account::signOut))),
                Layouts.card(Layouts.heading("Services"),
                        services,
                        Layouts.hint("To use other addresses, sign out and open the server settings."),
                        Layouts.toolbar(Layouts.button("Check again", this::check))));
        check();
    }

    private void check() {
        services.checking();
        workspace.tasks().run(() -> workspace.client().health(), services::show);
    }

    private void rename() {
        FormDialog form = new FormDialog(workspace.window(), "Change name", "Save");
        TextField name = form.text("displayName", "Display name", account.user().displayName());
        form.show(workspace.tasks(), () -> {
            String chosen = name.getText();
            return () -> workspace.client().auth().rename(chosen);
        }, session -> {
            account.userChanged(session.user());
            workspace.notify("Your name was changed");
            refresh();
        });
    }

    private void changePassword() {
        FormDialog form = new FormDialog(workspace.window(), "Change password", "Change password");
        PasswordField current = form.password("currentPassword", "Current password");
        PasswordField replacement = form.password("newPassword", "New password");
        PasswordField repeated = form.password("repeat", "New password again");
        form.note("Other computers signed in to this account are signed out.");
        form.show(workspace.tasks(), () -> {
            // The server never sees the second field, so only this program can compare them.
            if (!replacement.getText().equals(repeated.getText())) {
                throw new InputException("repeat", "The two new passwords differ");
            }
            String old = current.getText();
            String chosen = replacement.getText();
            return () -> {
                workspace.client().auth().changePassword(old, chosen);
                return true;
            };
        }, done -> workspace.notify("Your password was changed"));
    }
}
