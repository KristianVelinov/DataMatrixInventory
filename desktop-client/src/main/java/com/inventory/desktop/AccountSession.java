package com.inventory.desktop;

import com.inventory.client.model.User;
import java.util.UUID;

/** The signed-in user, for the screens that manage the account and its groups. */
public interface AccountSession {

    User user();

    /**
     * Fetches the user's groups again after they changed.
     *
     * @param preferred the group to select, or {@code null} to keep the current one if possible
     */
    void reloadGroups(UUID preferred);

    void userChanged(User user);

    void signOut();
}
