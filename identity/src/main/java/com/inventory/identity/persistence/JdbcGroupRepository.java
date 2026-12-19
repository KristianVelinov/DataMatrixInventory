package com.inventory.identity.persistence;

import com.inventory.common.auth.GroupId;
import com.inventory.common.auth.Role;
import com.inventory.common.error.DomainException;
import com.inventory.common.error.ErrorType;
import com.inventory.db.Database;
import com.inventory.db.RowMapper;
import com.inventory.identity.application.GroupRepository;
import com.inventory.identity.domain.Group;
import com.inventory.identity.domain.GroupNotEmptyException;
import com.inventory.identity.domain.InviteCode;
import com.inventory.identity.domain.Member;
import com.inventory.identity.domain.Membership;
import com.inventory.identity.domain.Username;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class JdbcGroupRepository implements GroupRepository {

    private static final String COLUMNS = "id, name, invite_code, created_at";

    private static final RowMapper<Group> GROUP = row -> new Group(
            new GroupId(row.getObject("id", UUID.class)),
            row.getString("name"),
            new InviteCode(row.getString("invite_code")),
            row.getObject("created_at", OffsetDateTime.class).toInstant());

    private final Database database;

    public JdbcGroupRepository(Database database) {
        this.database = database;
    }

    @Override
    public Group insert(GroupId id, String name, InviteCode inviteCode) {
        return database.sql("""
                INSERT INTO account_groups (id, name, invite_code)
                VALUES (:id, :name, :code)
                RETURNING\s""" + COLUMNS)
                .param("id", id.value())
                .param("name", name)
                .param("code", inviteCode.value())
                .single(GROUP);
    }

    @Override
    public Optional<Group> find(GroupId id) {
        return database.sql("SELECT " + COLUMNS + " FROM account_groups WHERE id = :id")
                .param("id", id.value())
                .optional(GROUP);
    }

    @Override
    public Optional<Group> findByInviteCode(InviteCode inviteCode) {
        return database.sql("SELECT " + COLUMNS + " FROM account_groups WHERE invite_code = :code")
                .param("code", inviteCode.value())
                .optional(GROUP);
    }

    @Override
    public void lock(GroupId id) {
        database.sql("SELECT id FROM account_groups WHERE id = :id FOR UPDATE")
                .param("id", id.value())
                .list(row -> row.getObject(1));
    }

    @Override
    public void rename(GroupId id, String name) {
        database.sql("UPDATE account_groups SET name = :name WHERE id = :id")
                .param("id", id.value())
                .param("name", name)
                .update();
    }

    @Override
    public void changeInviteCode(GroupId id, InviteCode inviteCode) {
        database.sql("UPDATE account_groups SET invite_code = :code WHERE id = :id")
                .param("id", id.value())
                .param("code", inviteCode.value())
                .update();
    }

    @Override
    public void delete(GroupId id) {
        try {
            database.sql("DELETE FROM account_groups WHERE id = :id").param("id", id.value()).update();
        } catch (DomainException e) {
            // Foreign keys of the record owners refuse it; their tables are none of our business.
            if (e.type() == ErrorType.CONFLICT) {
                throw new GroupNotEmptyException();
            }
            throw e;
        }
    }

    @Override
    public List<Membership> membershipsOf(UUID userId) {
        return database.sql("""
                SELECT g.id, g.name, m.role
                  FROM group_members m
                  JOIN account_groups g ON g.id = m.group_id
                 WHERE m.user_id = :user
                 ORDER BY g.name, g.id""")
                .param("user", userId)
                .list(row -> new Membership(
                        new GroupId(row.getObject("id", UUID.class)),
                        row.getString("name"),
                        Role.valueOf(row.getString("role"))));
    }

    @Override
    public List<Member> members(GroupId id) {
        return database.sql("""
                SELECT u.id, u.username, u.display_name, m.role, m.joined_at
                  FROM group_members m
                  JOIN users u ON u.id = m.user_id
                 WHERE m.group_id = :id
                 ORDER BY (m.role = 'OWNER') DESC, u.display_name, u.username""")
                .param("id", id.value())
                .list(row -> new Member(
                        row.getObject("id", UUID.class),
                        new Username(row.getString("username")),
                        row.getString("display_name"),
                        Role.valueOf(row.getString("role")),
                        row.getObject("joined_at", OffsetDateTime.class).toInstant()));
    }

    @Override
    public Optional<Role> roleOf(GroupId id, UUID userId) {
        return database.sql("SELECT role FROM group_members WHERE group_id = :id AND user_id = :user")
                .param("id", id.value())
                .param("user", userId)
                .optional(row -> Role.valueOf(row.getString(1)));
    }

    @Override
    public long ownerCount(GroupId id) {
        return database.sql("SELECT count(*) FROM group_members WHERE group_id = :id AND role = 'OWNER'")
                .param("id", id.value())
                .single(row -> row.getLong(1));
    }

    @Override
    public void addMember(GroupId id, UUID userId, Role role) {
        database.sql("""
                INSERT INTO group_members (group_id, user_id, role)
                VALUES (:id, :user, :role)
                ON CONFLICT DO NOTHING""")
                .param("id", id.value())
                .param("user", userId)
                .param("role", role.name())
                .update();
    }

    @Override
    public void changeRole(GroupId id, UUID userId, Role role) {
        database.sql("UPDATE group_members SET role = :role WHERE group_id = :id AND user_id = :user")
                .param("id", id.value())
                .param("user", userId)
                .param("role", role.name())
                .update();
    }

    @Override
    public void removeMember(GroupId id, UUID userId) {
        database.sql("DELETE FROM group_members WHERE group_id = :id AND user_id = :user")
                .param("id", id.value())
                .param("user", userId)
                .update();
    }

    @Override
    public void adoptGroupsWithoutMembers(UUID userId) {
        // One sign-up at a time, so only one account can adopt a group. The next statement
        // starts after the lock is held and therefore sees what the previous holder saved.
        database.sql("SELECT pg_advisory_xact_lock(hashtext('adopt_groups'))").list(row -> null);
        database.sql("""
                INSERT INTO group_members (group_id, user_id, role)
                SELECT g.id, :user, 'OWNER'
                  FROM account_groups g
                 WHERE NOT EXISTS (SELECT 1 FROM group_members m WHERE m.group_id = g.id)""")
                .param("user", userId)
                .update();
    }
}
