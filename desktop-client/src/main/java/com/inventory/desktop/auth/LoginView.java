package com.inventory.desktop.auth;

import com.inventory.client.ApiException;
import com.inventory.client.ServerAddresses;
import com.inventory.client.model.ServiceStatus;
import com.inventory.client.model.SessionInfo;
import com.inventory.desktop.account.ServicePanel;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.Layouts;
import java.util.List;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Signing in, creating an account, and saying where the server is. */
public final class LoginView {

    /** What the view needs from the application. */
    public interface Actions {

        ServerAddresses addresses();

        /** Connects to other servers from now on. */
        void useAddresses(ServerAddresses addresses);

        /**
         * @param displayName {@code null} to sign in, otherwise an account is created
         * @param done        receives the new session
         * @param failed      receives what went wrong
         */
        void authenticate(
                String username,
                String displayName,
                String password,
                Consumer<SessionInfo> done,
                Consumer<Throwable> failed);

        void signedIn(SessionInfo session, boolean remember);

        void checkServices(Consumer<List<ServiceStatus>> done);
    }

    private final Actions actions;
    private final StackPane view;
    private final Label heading = Layouts.title("Sign in");
    private final TextField username = new TextField();
    private final TextField displayName = new TextField();
    private final PasswordField password = new PasswordField();
    private final PasswordField repeated = new PasswordField();
    private final CheckBox remember = new CheckBox("Keep me signed in on this computer");
    private final Label problem = new Label();
    private final Button submit = Layouts.primary("Sign in", this::submit);
    private final Hyperlink other = new Hyperlink();
    private final VBox signUpFields = new VBox(8);
    private final VBox repeatFields = new VBox(8);
    private final TextField inventory = new TextField();
    private final TextField scanner = new TextField();
    private final TextField documents = new TextField();
    private boolean creating;

    public LoginView(Actions actions, String lastUsername, boolean rememberByDefault, String message) {
        this.actions = actions;
        username.setText(lastUsername);
        remember.setSelected(rememberByDefault);

        signUpFields.getChildren().addAll(new Label("Display name"), displayName);
        displayName.setPromptText("How other members see you");
        repeatFields.getChildren().addAll(new Label("Password again"), repeated);
        problem.getStyleClass().add("problem");
        problem.setWrapText(true);
        problem.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        submit.setDefaultButton(true);
        submit.setMaxWidth(Double.MAX_VALUE);
        other.setOnAction(event -> arrange(!creating));

        VBox card = Layouts.card(
                heading,
                new VBox(8, new Label("Username"), username),
                signUpFields,
                new VBox(8, new Label("Password"), password),
                repeatFields,
                remember,
                problem,
                submit,
                other);
        card.setMaxWidth(380);

        TitledPane servers = serverSettings();
        servers.setMaxWidth(380);
        VBox column = new VBox(14, Layouts.title("Data Matrix Inventory"), card, servers);
        column.setAlignment(Pos.TOP_CENTER);
        column.getStyleClass().add("login");
        var scroll = Layouts.scroll(column);
        view = new StackPane(scroll);

        arrange(false);
        explain(message);
    }

    public Parent view() {
        return view;
    }

    /** Puts the cursor where typing starts. */
    public void focus() {
        (username.getText().isEmpty() ? username : password).requestFocus();
    }

    private void arrange(boolean create) {
        creating = create;
        heading.setText(create ? "Create an account" : "Sign in");
        submit.setText(create ? "Create account" : "Sign in");
        other.setText(create ? "I already have an account" : "Create a new account");
        for (VBox fields : List.of(signUpFields, repeatFields)) {
            fields.setVisible(create);
            fields.setManaged(create);
        }
        password.setPromptText(create ? "At least 8 characters" : "");
        explain(null);
    }

    private TitledPane serverSettings() {
        fill(actions.addresses());
        ServicePanel status = new ServicePanel();
        VBox content = new VBox(8,
                new Label("Inventory service"), inventory,
                new Label("Scanner gateway"), scanner,
                new Label("Document service"), documents,
                Layouts.toolbar(
                        Layouts.button("Save and test", () -> {
                            if (applyAddresses()) {
                                status.checking();
                                actions.checkServices(status::show);
                            }
                        }),
                        Layouts.button("This computer", () -> fill(ServerAddresses.LOCAL))),
                status);
        TitledPane pane = new TitledPane("Server settings", content);
        pane.setExpanded(false);
        return pane;
    }

    private void fill(ServerAddresses addresses) {
        inventory.setText(addresses.inventory());
        scanner.setText(addresses.scanner());
        documents.setText(addresses.documents());
    }

    private boolean applyAddresses() {
        try {
            ServerAddresses typed =
                    new ServerAddresses(inventory.getText(), scanner.getText(), documents.getText());
            if (!typed.equals(actions.addresses())) {
                actions.useAddresses(typed);
            }
            fill(typed);
            explain(null);
            return true;
        } catch (IllegalArgumentException invalid) {
            explain(invalid.getMessage());
            return false;
        }
    }

    private void submit() {
        if (creating && !password.getText().equals(repeated.getText())) {
            explain("The two passwords differ.");
            return;
        }
        if (!applyAddresses()) {
            return;
        }
        explain(null);
        submit.setDisable(true);
        actions.authenticate(
                username.getText().strip(),
                creating ? displayName.getText() : null,
                password.getText(),
                session -> actions.signedIn(session, remember.isSelected()),
                error -> {
                    submit.setDisable(false);
                    String message = Format.message(error);
                    if (error instanceof ApiException api && api.field() != null
                            && !message.toLowerCase().contains(api.field().toLowerCase())) {
                        message = api.field() + ": " + message;
                    }
                    explain(message);
                });
    }

    private void explain(String message) {
        problem.setText(message);
        problem.setVisible(message != null);
        problem.setManaged(message != null);
    }
}
