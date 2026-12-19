-- Fail early on a database that cannot ignore letter case in Cyrillic text (e.g. locale "C").
DO $$
BEGIN
    IF lower('Ж') <> 'ж' THEN
        RAISE EXCEPTION 'The database locale cannot lower-case Cyrillic. Recreate it with a UTF-8 locale.';
    END IF;
END
$$;

-- Keeps updated_at correct for every writer, including manual SQL.
CREATE FUNCTION set_updated_at() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END
$$;

-- IDs are printed on labels, so they can never change.
CREATE FUNCTION forbid_id_change() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'The ID of a % row is permanent', TG_TABLE_NAME
        USING ERRCODE = 'integrity_constraint_violation';
END
$$;

-- MAXVALUE stops the sequence before the ID would need an eighth digit.
CREATE SEQUENCE box_id_seq MINVALUE 1 MAXVALUE 9999999 NO CYCLE;

CREATE FUNCTION next_box_id() RETURNS text
    LANGUAGE sql VOLATILE AS
$$ SELECT 'B' || lpad(nextval('box_id_seq')::text, 7, '0') $$;

-- Minimal for now: items need it as a foreign key target.
CREATE TABLE boxes (
    id          text        PRIMARY KEY DEFAULT next_box_id(),
    name        text        NOT NULL,
    description text,
    location    text,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT boxes_id_format          CHECK (id ~ '^B[0-9]{7}$'),
    CONSTRAINT boxes_name_valid         CHECK (btrim(name) <> '' AND char_length(name) <= 200),
    CONSTRAINT boxes_description_length CHECK (char_length(description) <= 4000),
    CONSTRAINT boxes_location_length    CHECK (char_length(location) <= 200)
);

CREATE TRIGGER boxes_set_updated_at
    BEFORE UPDATE ON boxes
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER boxes_forbid_id_change
    BEFORE UPDATE OF id ON boxes
    FOR EACH ROW WHEN (OLD.id IS DISTINCT FROM NEW.id) EXECUTE FUNCTION forbid_id_change();
