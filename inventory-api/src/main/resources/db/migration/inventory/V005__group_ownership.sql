-- Every box and item belongs to one group (see the identity module's tables).
DO $$
BEGIN
    IF to_regclass('account_groups') IS NULL THEN
        RAISE EXCEPTION 'The identity migrations must run before the inventory migrations';
    END IF;
END
$$;

ALTER TABLE boxes ADD COLUMN group_id uuid;
ALTER TABLE items ADD COLUMN group_id uuid;

-- Records from before accounts existed go to the group set aside for them. Handing them over
-- is not a change to them, so their timestamps stay.
ALTER TABLE boxes DISABLE TRIGGER boxes_set_updated_at;
ALTER TABLE items DISABLE TRIGGER items_set_updated_at;
UPDATE boxes SET group_id = (SELECT id FROM account_groups ORDER BY created_at, id LIMIT 1);
UPDATE items SET group_id = (SELECT id FROM account_groups ORDER BY created_at, id LIMIT 1);
ALTER TABLE boxes ENABLE TRIGGER boxes_set_updated_at;
ALTER TABLE items ENABLE TRIGGER items_set_updated_at;

ALTER TABLE boxes
    ALTER COLUMN group_id SET NOT NULL,
    ADD CONSTRAINT boxes_group_fk FOREIGN KEY (group_id) REFERENCES account_groups (id) ON DELETE RESTRICT,
    ADD CONSTRAINT boxes_id_group_key UNIQUE (id, group_id);

ALTER TABLE items
    ALTER COLUMN group_id SET NOT NULL,
    ADD CONSTRAINT items_group_fk FOREIGN KEY (group_id) REFERENCES account_groups (id) ON DELETE RESTRICT,
    ADD CONSTRAINT items_id_group_key UNIQUE (id, group_id);

-- An item can only be in a box of its own group.
ALTER TABLE items
    DROP CONSTRAINT items_box_id_fkey,
    ADD CONSTRAINT items_box_fk FOREIGN KEY (box_id, group_id)
        REFERENCES boxes (id, group_id) ON DELETE RESTRICT;

-- Labels, documents and scans rely on a record never changing hands.
CREATE FUNCTION forbid_group_change() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'A % row cannot move to another group', TG_TABLE_NAME
        USING ERRCODE = 'integrity_constraint_violation';
END
$$;

CREATE TRIGGER boxes_forbid_group_change
    BEFORE UPDATE OF group_id ON boxes
    FOR EACH ROW WHEN (OLD.group_id IS DISTINCT FROM NEW.group_id) EXECUTE FUNCTION forbid_group_change();

CREATE TRIGGER items_forbid_group_change
    BEFORE UPDATE OF group_id ON items
    FOR EACH ROW WHEN (OLD.group_id IS DISTINCT FROM NEW.group_id) EXECUTE FUNCTION forbid_group_change();

-- Every query is now limited to one group.
DROP INDEX boxes_name_idx, items_category_idx, items_manufacturer_idx, items_recent_idx;
CREATE INDEX boxes_name_idx ON boxes (group_id, name, id);
CREATE INDEX items_group_idx ON items (group_id);
CREATE INDEX items_category_idx ON items (group_id, lower(category));
CREATE INDEX items_manufacturer_idx ON items (group_id, lower(manufacturer));
CREATE INDEX items_recent_idx ON items (group_id, updated_at DESC, id) WHERE archived_at IS NULL;
