package com.inventory.desktop;

import com.inventory.client.ServerAddresses;
import java.util.Optional;
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * What the program remembers between starts, in the user's preferences (the registry on
 * Windows). Passwords are never stored. A session token is stored only if the user asks to stay
 * signed in; it is readable by programs running as that user.
 */
final class Settings {

    private static final String TOKEN = "token";
    private static final String TOKEN_SERVER = "tokenServer";

    private final Preferences store;

    Settings(Preferences store) {
        this.store = store;
    }

    static Settings ofUser() {
        // -Dinventory.profile=name keeps separate settings, e.g. to try a second account.
        String profile = System.getProperty("inventory.profile", "default");
        return new Settings(Preferences.userRoot().node("com/inventory/desktop/" + profile));
    }

    ServerAddresses addresses() {
        try {
            return new ServerAddresses(
                    store.get("inventory", ServerAddresses.LOCAL.inventory()),
                    store.get("scanner", ServerAddresses.LOCAL.scanner()),
                    store.get("documents", ServerAddresses.LOCAL.documents()));
        } catch (IllegalArgumentException damaged) {
            return ServerAddresses.LOCAL;
        }
    }

    void saveAddresses(ServerAddresses addresses) {
        store.put("inventory", addresses.inventory());
        store.put("scanner", addresses.scanner());
        store.put("documents", addresses.documents());
        save();
    }

    String lastUsername() {
        return store.get("username", "");
    }

    void saveUsername(String username) {
        store.put("username", username);
        save();
    }

    Optional<UUID> lastGroup() {
        try {
            return Optional.ofNullable(store.get("group", null)).map(UUID::fromString);
        } catch (IllegalArgumentException damaged) {
            return Optional.empty();
        }
    }

    void saveGroup(UUID group) {
        store.put("group", group.toString());
        save();
    }

    /** The stored token, but only for the server that issued it. */
    Optional<String> token(ServerAddresses addresses) {
        return addresses.inventory().equals(store.get(TOKEN_SERVER, null))
                ? Optional.ofNullable(store.get(TOKEN, null))
                : Optional.empty();
    }

    void saveToken(ServerAddresses addresses, String token) {
        store.put(TOKEN, token);
        store.put(TOKEN_SERVER, addresses.inventory());
        save();
    }

    void forgetToken() {
        store.remove(TOKEN);
        store.remove(TOKEN_SERVER);
        save();
    }

    private void save() {
        try {
            store.flush();
        } catch (BackingStoreException e) {
            // Remembering is a convenience; the program works without it.
            System.getLogger(Settings.class.getName())
                    .log(System.Logger.Level.WARNING, "Cannot save settings", e);
        }
    }
}
