package com.inventory.client;

import com.inventory.client.model.SessionInfo;
import java.util.Map;

/** Signing up and in, and the signed-in account. */
public final class AuthApi {

    private final Transport inventory;
    private final Session session;

    AuthApi(Transport inventory, Session session) {
        this.inventory = inventory;
        this.session = session;
    }

    /** Creates an account and signs in to it. */
    public SessionInfo signUp(String username, String displayName, String password) {
        session.clear();
        return remember(inventory.post("/api/v1/auth/signup",
                Map.of("username", username, "displayName", displayName, "password", password),
                SessionInfo.class));
    }

    public SessionInfo signIn(String username, String password) {
        session.clear();
        return remember(inventory.post("/api/v1/auth/login",
                Map.of("username", username, "password", password),
                SessionInfo.class));
    }

    /** Ends the session on the server; it is forgotten here even if that fails. */
    public void signOut() {
        try {
            inventory.post("/api/v1/auth/logout", null);
        } finally {
            session.clear();
        }
    }

    /** The account and its groups as they are now. */
    public SessionInfo current() {
        return inventory.get("/api/v1/auth/session", SessionInfo.class);
    }

    public SessionInfo rename(String displayName) {
        return inventory.put("/api/v1/account", Map.of("displayName", displayName), SessionInfo.class);
    }

    /** Also signs the account out everywhere else. */
    public void changePassword(String currentPassword, String newPassword) {
        inventory.put("/api/v1/account/password",
                Map.of("currentPassword", currentPassword, "newPassword", newPassword));
    }

    private SessionInfo remember(SessionInfo info) {
        session.resume(info.token());
        return info;
    }
}
