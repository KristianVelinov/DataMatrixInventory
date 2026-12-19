CREATE FUNCTION identity_set_updated_at() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END
$$;

CREATE TABLE users (
    id            uuid        PRIMARY KEY,
    -- stored in lower case, so names differing only in case cannot both exist
    username      text        NOT NULL UNIQUE,
    display_name  text        NOT NULL,
    -- algorithm, cost, salt and hash; never the password
    password_hash text        NOT NULL,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT users_username_format    CHECK (username ~ '^[a-z0-9][a-z0-9._-]{2,31}$'),
    CONSTRAINT users_display_name_valid CHECK (btrim(display_name) <> '' AND char_length(display_name) <= 100),
    CONSTRAINT users_password_is_hashed CHECK (password_hash LIKE 'pbkdf2-sha256$%')
);

CREATE TRIGGER users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION identity_set_updated_at();

CREATE TABLE sessions (
    -- SHA-256 of the token: reading this table does not let anyone sign in
    token_hash bytea       PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,

    CONSTRAINT sessions_token_hash_length CHECK (octet_length(token_hash) = 32)
);

CREATE INDEX sessions_user_idx ON sessions (user_id);
CREATE INDEX sessions_expiry_idx ON sessions (expires_at);

-- A family, school, lab, company...: whoever shares a set of boxes, items and documents.
CREATE TABLE account_groups (
    id          uuid        PRIMARY KEY,
    name        text        NOT NULL,
    invite_code text        NOT NULL UNIQUE,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT account_groups_name_valid  CHECK (btrim(name) <> '' AND char_length(name) <= 100),
    CONSTRAINT account_groups_code_format CHECK (invite_code ~ '^[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$')
);

CREATE TRIGGER account_groups_updated_at
    BEFORE UPDATE ON account_groups
    FOR EACH ROW EXECUTE FUNCTION identity_set_updated_at();

CREATE TABLE group_members (
    group_id  uuid        NOT NULL REFERENCES account_groups (id) ON DELETE CASCADE,
    user_id   uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role      text        NOT NULL,
    joined_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (group_id, user_id),

    CONSTRAINT group_members_role_known CHECK (role IN ('OWNER', 'MEMBER'))
);

CREATE INDEX group_members_user_idx ON group_members (user_id);

-- Records created before accounts existed need a group. It has no members; the first account
-- to sign up becomes its owner.
DO $$
DECLARE
    table_name text;
    present    boolean;
    has_data   boolean := false;
BEGIN
    FOREACH table_name IN ARRAY ARRAY['boxes', 'items', 'documents'] LOOP
        IF to_regclass(table_name) IS NOT NULL THEN
            EXECUTE format('SELECT EXISTS (SELECT 1 FROM %I)', table_name) INTO present;
            has_data := has_data OR present;
        END IF;
    END LOOP;

    IF has_data THEN
        INSERT INTO account_groups (id, name, invite_code)
        SELECT gen_random_uuid(),
               'Existing records',
               substr(code, 1, 4) || '-' || substr(code, 5, 4) || '-' || substr(code, 9, 4)
          FROM (SELECT upper(replace(gen_random_uuid()::text, '-', '')) AS code) AS random;
    END IF;
END
$$;
