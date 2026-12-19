package com.inventory.identity.http;

import com.inventory.common.auth.Account;
import com.inventory.common.auth.GroupId;
import com.inventory.common.auth.Role;
import com.inventory.common.error.InvalidValueException;
import com.inventory.common.http.Access;
import com.inventory.common.http.HttpModule;
import com.inventory.common.http.Request;
import com.inventory.common.http.Response;
import com.inventory.common.http.Router;
import com.inventory.identity.application.Accounts;
import com.inventory.identity.application.GroupView;
import com.inventory.identity.application.Groups;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Groups are addressed by their path, so these routes need an account only; the use cases
 * check membership and role.
 */
public final class GroupController implements HttpModule {

    private static final String BASE = "/api/v1/groups";

    private final Groups groups;
    private final Accounts accounts;

    public GroupController(Groups groups, Accounts accounts) {
        this.groups = groups;
        this.accounts = accounts;
    }

    @Override
    public void register(Router router) {
        router.get(BASE, Access.ACCOUNT, this::mine)
                .post(BASE, Access.ACCOUNT, this::create)
                .post(BASE + "/join", Access.ACCOUNT, this::join)
                .get(BASE + "/{groupId}", Access.ACCOUNT,
                        request -> ok(groups.get(account(request), id(request))))
                .put(BASE + "/{groupId}", Access.ACCOUNT, this::rename)
                .delete(BASE + "/{groupId}", Access.ACCOUNT, request -> {
                    groups.delete(account(request), id(request));
                    return Response.noContent();
                })
                .post(BASE + "/{groupId}/invite-code", Access.ACCOUNT,
                        request -> ok(groups.newInviteCode(account(request), id(request))))
                .put(BASE + "/{groupId}/members/{userId}", Access.ACCOUNT, this::changeRole)
                .delete(BASE + "/{groupId}/members/{userId}", Access.ACCOUNT, request -> {
                    groups.removeMember(account(request), id(request), userId(request));
                    return Response.noContent();
                });
    }

    private Response mine(Request request) {
        SessionResponse session = SessionResponse.from(accounts.session(request.caller().token()));
        return Response.ok(Map.of("groups", session.groups()));
    }

    private Response create(Request request) throws IOException {
        GroupView created = groups.create(account(request), request.body(Bodies.GroupName.class).name());
        return Response.created(BASE + "/" + created.group().id(), GroupResponse.from(created));
    }

    private Response join(Request request) throws IOException {
        return ok(groups.join(account(request), request.body(Bodies.Join.class).inviteCode()));
    }

    private Response rename(Request request) throws IOException {
        GroupId id = id(request);
        return ok(groups.rename(account(request), id, request.body(Bodies.GroupName.class).name()));
    }

    private Response changeRole(Request request) throws IOException {
        GroupId id = id(request);
        UUID userId = userId(request);
        Role role = role(request.body(Bodies.RoleChange.class).role());
        return ok(groups.changeRole(account(request), id, userId, role));
    }

    private static Role role(String value) {
        try {
            return Role.valueOf(value == null ? "" : value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidValueException("role", "must be OWNER or MEMBER");
        }
    }

    private static Account account(Request request) {
        return request.caller().account();
    }

    private static GroupId id(Request request) {
        return GroupId.parse(request.pathParam("groupId"));
    }

    private static UUID userId(Request request) {
        String value = request.pathParam("userId");
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw new InvalidValueException("userId", "must be a UUID");
        }
    }

    private static Response ok(GroupView view) {
        return Response.ok(GroupResponse.from(view));
    }
}
