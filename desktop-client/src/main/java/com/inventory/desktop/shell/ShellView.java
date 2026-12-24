package com.inventory.desktop.shell;

import com.inventory.client.InventoryClient;
import com.inventory.client.model.GroupRef;
import com.inventory.client.model.SessionInfo;
import com.inventory.client.model.User;
import com.inventory.desktop.AccountSession;
import com.inventory.desktop.Screen;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.account.AccountScreen;
import com.inventory.desktop.boxes.BoxesScreen;
import com.inventory.desktop.documents.DocumentsScreen;
import com.inventory.desktop.group.GroupScreen;
import com.inventory.desktop.items.ItemsScreen;
import com.inventory.desktop.scan.ScanScreen;
import com.inventory.desktop.ui.Fields;
import com.inventory.desktop.ui.Layouts;
import com.inventory.desktop.ui.Tasks;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javafx.animation.PauseTransition;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;

/** The signed-in window: navigation, the group switcher and the current screen. */
public final class ShellView implements Workspace, AccountSession {

    /** What the window needs from the application. */
    public interface Host {

        InventoryClient client();

        Tasks tasks();

        Window window();

        void openExternally(String uri);

        void groupSelected(UUID group);

        void signOut();
    }

    private enum Page {
        ITEMS("Items", true),
        BOXES("Boxes", true),
        DOCUMENTS("Documents", true),
        SCAN("Scan", true),
        GROUP("Group", false),
        ACCOUNT("Account", false);

        private final String title;
        private final boolean needsGroup;

        Page(String title, boolean needsGroup) {
            this.title = title;
            this.needsGroup = needsGroup;
        }
    }

    private final Host host;
    private final BorderPane view = new BorderPane();
    private final ComboBox<GroupRef> groupChoice;
    private final TextField openId = Fields.text("Open by ID, e.g. A0000001", 210);
    private final Button openButton = Layouts.button("Open", this::openRecord);
    private final Label message = new Label();
    private final PauseTransition messageTimer = new PauseTransition(Duration.seconds(6));
    private final Label userName = new Label();
    private final List<ToggleButton> navigation = new ArrayList<>();

    private User user;
    private List<GroupRef> groups;
    private GroupRef group;
    private ItemsScreen items;
    private BoxesScreen boxes;
    private List<Screen> screens;
    private Page page;
    private boolean updating;

    public ShellView(Host host, SessionInfo session, UUID preferredGroup) {
        this.host = host;
        this.user = session.user();
        this.groups = session.groups();
        this.groupChoice = Fields.choice(List.of(), null, GroupRef::name);
        groupChoice.setPromptText("No group yet");
        groupChoice.setPrefWidth(220);
        groupChoice.setOnAction(event -> {
            GroupRef chosen = groupChoice.getValue();
            if (!updating && chosen != null && !chosen.equals(group)) {
                select(chosen);
            }
        });
        openId.setOnAction(event -> openRecord());
        messageTimer.setOnFinished(event -> message.setText(""));

        view.setLeft(sidebar());
        view.setTop(topBar());
        message.getStyleClass().add("message");
        view.setBottom(message);
        message.setMaxWidth(Double.MAX_VALUE);
        view.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.F5) {
                reload();
            }
        });
        select(choose(preferredGroup));
    }

    public Parent view() {
        return view;
    }

    // Workspace

    @Override
    public InventoryClient client() {
        return host.client();
    }

    @Override
    public Tasks tasks() {
        return host.tasks();
    }

    @Override
    public Window window() {
        return host.window();
    }

    @Override
    public GroupRef group() {
        return group;
    }

    @Override
    public void showItem(String id) {
        navigate(Page.ITEMS);
        items.open(id);
    }

    @Override
    public void showBox(String id) {
        navigate(Page.BOXES);
        boxes.open(id);
    }

    @Override
    public void openExternally(String uri) {
        host.openExternally(uri);
    }

    @Override
    public void notify(String text) {
        message.setText(text);
        messageTimer.playFromStart();
    }

    // AccountSession

    @Override
    public User user() {
        return user;
    }

    @Override
    public void userChanged(User changed) {
        user = changed;
        userName.setText(changed.displayName());
    }

    @Override
    public void signOut() {
        host.signOut();
    }

    @Override
    public void reloadGroups(UUID preferred) {
        tasks().run(() -> client().groups().mine(), found -> {
            boolean changed = !found.equals(groups);
            groups = found;
            GroupRef next = choose(preferred != null ? preferred : group == null ? null : group.id());
            // Rebuilding only on a change keeps a refused request from repeating itself forever.
            if (changed || !java.util.Objects.equals(next, group)) {
                select(next);
            }
        });
    }

    private void reload() {
        reloadGroups(null);
        screen(page).refresh();
    }

    private GroupRef choose(UUID preferred) {
        return groups.stream()
                .filter(candidate -> candidate.id().equals(preferred))
                .findFirst()
                .orElse(groups.isEmpty() ? null : groups.get(0));
    }

    /** Switches to a group: every screen starts afresh, so nothing of another group remains. */
    private void select(GroupRef chosen) {
        group = chosen;
        client().session().selectGroup(chosen == null ? null : chosen.id());
        if (chosen != null) {
            host.groupSelected(chosen.id());
        }
        updating = true;
        groupChoice.getItems().setAll(groups);
        groupChoice.setValue(chosen);
        updating = false;
        openId.setDisable(chosen == null);
        openButton.setDisable(chosen == null);

        items = new ItemsScreen(this);
        boxes = new BoxesScreen(this);
        screens = List.of(items, boxes, new DocumentsScreen(this), new ScanScreen(this),
                new GroupScreen(this, this), new AccountScreen(this, this));
        for (Page candidate : Page.values()) {
            navigation.get(candidate.ordinal()).setDisable(candidate.needsGroup && chosen == null);
        }
        Page start = page == null ? Page.ITEMS : page;
        navigate(start.needsGroup && chosen == null ? Page.GROUP : start);
    }

    private Screen screen(Page which) {
        return screens.get(which.ordinal());
    }

    private void navigate(Page target) {
        page = target;
        navigation.get(target.ordinal()).setSelected(true);
        Screen screen = screen(target);
        view.setCenter(screen.view());
        screen.refresh();
    }

    private VBox sidebar() {
        VBox bar = new VBox(2);
        bar.getStyleClass().add("sidebar");
        ToggleGroup toggles = new ToggleGroup();
        for (Page target : Page.values()) {
            ToggleButton button = new ToggleButton(target.title);
            button.setToggleGroup(toggles);
            button.setMaxWidth(Double.MAX_VALUE);
            // Pressing the selected entry again reloads it and keeps it selected.
            button.setOnAction(event -> navigate(target));
            navigation.add(button);
            if (target == Page.GROUP) {
                bar.getChildren().add(Layouts.spacer());
            }
            bar.getChildren().add(button);
        }
        return bar;
    }

    private HBox topBar() {
        ProgressIndicator busy = new ProgressIndicator();
        busy.setPrefSize(18, 18);
        busy.setMaxSize(18, 18);
        busy.visibleProperty().bind(tasks().busyProperty());
        userName.setText(user.displayName());
        HBox bar = Layouts.row(
                new Label("Group"), groupChoice,
                openId, openButton,
                Layouts.spacer(),
                busy,
                userName,
                Layouts.button("Refresh", this::reload));
        bar.getStyleClass().add("top-bar");
        return bar;
    }

    private void openRecord() {
        String id = openId.getText().strip().toUpperCase(java.util.Locale.ROOT);
        if (id.isEmpty() || group == null) {
            return;
        }
        tasks().run(() -> client().records().find(id), record -> {
            openId.clear();
            if (record.box() != null) {
                showBox(record.id());
            } else {
                showItem(record.id());
            }
        });
    }
}
