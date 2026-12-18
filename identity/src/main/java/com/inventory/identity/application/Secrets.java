package com.inventory.identity.application;

import com.inventory.identity.domain.InviteCode;

/** Unguessable values. */
public interface Secrets {

    String newSessionToken();

    InviteCode newInviteCode();

    /** What is stored in place of a session token. */
    byte[] digest(String token);
}
