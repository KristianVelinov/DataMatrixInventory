package com.inventory.desktop;

import com.inventory.client.ApiException;
import com.inventory.client.InventoryClient;
import com.inventory.client.ServerAddresses;
import com.inventory.client.model.ServiceStatus;
import com.inventory.client.model.SessionInfo;
import com.inventory.desktop.auth.LoginView;
import com.inventory.desktop.shell.ShellView;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.Layouts;
import com.inventory.desktop.ui.Tasks;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * The composition root of the desktop client: creates the parts and moves between signing in and
 * the main window.
 */
public final class DesktopApp extends Application implements LoginView.Actions, ShellView.Host, Tasks.Failures {

    private final Settings settings = Settings.ofUser();
    private final StackPane root = new StackPane();
    private InventoryClient client;
    private Tasks tasks;
    private Stage stage;
    private ShellView shell;
    private boolean remembering;

    @Override
    public void start(Stage primary) {
        stage = primary;
        client = new InventoryClient(settings.addresses());
        tasks = new Tasks(() -> stage, this);

        Scene scene = new Scene(root, 1200, 780);
        scene.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("app.css"), "app.css").toExternalForm());
        stage.setTitle("Data Matrix Inventory");
        stage.setMinWidth(1000);
        stage.setMinHeight(600);
        stage.setScene(scene);
        stage.show();

        settings.token(client.addresses()).ifPresentOrElse(this::resume, () -> showLogin(null));
    }

    @Override
    public void stop() {
        if (tasks != null) {
            tasks.close();
        }
        if (client != null) {
            client.close();
        }
    }

    /** Continues the session remembered from last time. */
    private void resume(String token) {
        remembering = true;
        client.session().resume(token);
        VBox waiting = new VBox(12,
                Layouts.hint("Connecting…"),
                Layouts.button("Sign in again instead", () -> {
                    client.session().clear();
                    showLogin(null);
                }));
        waiting.setAlignment(Pos.CENTER);
        show(waiting);
        tasks.run(() -> client.auth().current(), session -> {
            // The user may have given up waiting.
            if (token.equals(client.session().token())) {
                showShell(session);
            }
        }, error -> {
            if (token.equals(client.session().token())) {
                // The server may only be down: the stored token is kept for the next start.
                client.session().clear();
                showLogin(Format.message(error));
            }
            return true;
        });
    }

    private void showLogin(String message) {
        shell = null;
        stage.setTitle("Data Matrix Inventory");
        LoginView login = new LoginView(this, settings.lastUsername(), remembering, message);
        show(login.view());
        login.focus();
    }

    private void showShell(SessionInfo session) {
        shell = new ShellView(this, session, settings.lastGroup().orElse(null));
        show(shell.view());
    }

    private void show(Parent content) {
        root.getChildren().setAll(content);
    }

    // LoginView.Actions

    @Override
    public ServerAddresses addresses() {
        return client.addresses();
    }

    @Override
    public void useAddresses(ServerAddresses addresses) {
        InventoryClient before = client;
        client = new InventoryClient(addresses);
        before.close();
        settings.saveAddresses(addresses);
    }

    @Override
    public void authenticate(
            String username,
            String displayName,
            String password,
            Consumer<SessionInfo> done,
            Consumer<Throwable> failed) {
        InventoryClient current = client;
        tasks.run(
                () -> displayName == null
                        ? current.auth().signIn(username, password)
                        : current.auth().signUp(username, displayName, password),
                done,
                error -> {
                    failed.accept(error);
                    return true;
                });
    }

    @Override
    public void signedIn(SessionInfo session, boolean remember) {
        remembering = remember;
        settings.saveUsername(session.user().username());
        if (remember) {
            settings.saveToken(client.addresses(), session.token());
        } else {
            settings.forgetToken();
        }
        showShell(session);
    }

    @Override
    public void checkServices(Consumer<List<ServiceStatus>> done) {
        InventoryClient current = client;
        tasks.run(current::health, done);
    }

    // ShellView.Host

    @Override
    public InventoryClient client() {
        return client;
    }

    @Override
    public Tasks tasks() {
        return tasks;
    }

    @Override
    public Window window() {
        return stage;
    }

    @Override
    public void openExternally(String uri) {
        getHostServices().showDocument(uri);
    }

    @Override
    public void groupSelected(UUID group) {
        settings.saveGroup(group);
    }

    @Override
    public void signOut() {
        InventoryClient current = client;
        settings.forgetToken();
        remembering = false;
        tasks.run(() -> {
            current.auth().signOut();
            return null;
        }, nothing -> showLogin(null), error -> {
            // The token is forgotten here either way.
            showLogin(error instanceof ApiException
                    ? "Signed out on this computer only: " + error.getMessage()
                    : Format.message(error));
            return true;
        });
    }

    // Tasks.Failures

    @Override
    public String token() {
        return client.session().token();
    }

    @Override
    public void signedOut(ApiException error) {
        client.session().clear();
        settings.forgetToken();
        // Dialogs of the ended session must not stay open.
        List.copyOf(Window.getWindows()).stream()
                .filter(window -> window != stage)
                .forEach(Window::hide);
        showLogin("Please sign in again. " + error.getMessage());
    }

    @Override
    public void forbidden() {
        if (shell != null) {
            shell.reloadGroups(null);
        }
    }
}
