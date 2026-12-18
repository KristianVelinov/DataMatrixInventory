package com.inventory.identity.application;

import com.inventory.common.auth.Account;

/** Use cases around a person's own account. */
public interface Accounts {

    SignedIn signUp(String username, String displayName, String password);

    SignedIn signIn(String username, String password);

    void signOut(String token);

    SessionView session(String token);

    SessionView rename(Account account, String token, String displayName);

    /** Also ends every other session of the account. */
    void changePassword(Account account, String token, String currentPassword, String newPassword);
}
