package com.inventory.desktop;

import com.inventory.client.InventoryClient;
import com.inventory.client.model.GroupRef;
import com.inventory.desktop.ui.Tasks;
import javafx.stage.Window;

/** What a screen may use. Screens know this, not the window around them. */
public interface Workspace {

    InventoryClient client();

    Tasks tasks();

    Window window();

    /** The selected group, or {@code null} if the user belongs to none. */
    GroupRef group();

    /** Whether the user's role allows changes; if not, screens do not offer them. */
    default boolean canWrite() {
        return group() != null && group().canWrite();
    }

    void showItem(String id);

    void showBox(String id);

    /** Hands a web address or a file address to the program the system uses for it. */
    void openExternally(String uri);

    /** A short confirmation that something happened. */
    void notify(String message);
}
