package com.inventory.identity.http;

/** Request bodies. */
final class Bodies {

    record SignUp(String username, String displayName, String password) {
    }

    record SignIn(String username, String password) {
    }

    record Profile(String displayName) {
    }

    record PasswordChange(String currentPassword, String newPassword) {
    }

    record GroupName(String name) {
    }

    record Join(String inviteCode) {
    }

    record RoleChange(String role) {
    }

    private Bodies() {
    }
}
