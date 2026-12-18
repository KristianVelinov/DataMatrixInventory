package com.inventory.identity.domain;

import com.inventory.common.auth.GroupId;
import com.inventory.common.validation.Texts;
import java.time.Instant;
import java.util.Objects;

/** People who share a set of records. */
public record Group(GroupId id, String name, InviteCode inviteCode, Instant createdAt) {

    public Group {
        Objects.requireNonNull(id, "id");
        name = name(name);
        Objects.requireNonNull(inviteCode, "inviteCode");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    public static String name(String value) {
        return Texts.required(value, "name", 100);
    }
}
