-- Documents belong to the same groups as the items they describe.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_attribute
                    WHERE attrelid = to_regclass('items') AND attname = 'group_id' AND NOT attisdropped) THEN
        RAISE EXCEPTION 'The items table has no groups yet. Start the new inventory-api once before document-api.';
    END IF;
END $$;

ALTER TABLE documents ADD COLUMN group_id uuid;
ALTER TABLE item_documents ADD COLUMN group_id uuid;

-- A document from before accounts existed goes where its item went, or else to the group set
-- aside for old records. Handing it over is not a change to it.
ALTER TABLE documents DISABLE TRIGGER documents_updated_at;
UPDATE documents d
   SET group_id = coalesce(
           (SELECT i.group_id
              FROM item_documents l
              JOIN items i ON i.id = l.item_id
             WHERE l.document_id = d.id
             ORDER BY i.id
             LIMIT 1),
           (SELECT g.id FROM account_groups g ORDER BY g.created_at, g.id LIMIT 1));
ALTER TABLE documents ENABLE TRIGGER documents_updated_at;
UPDATE item_documents l
   SET group_id = (SELECT d.group_id FROM documents d WHERE d.id = l.document_id);

ALTER TABLE documents
    ALTER COLUMN group_id SET NOT NULL,
    ADD CONSTRAINT documents_group_fk FOREIGN KEY (group_id) REFERENCES account_groups (id) ON DELETE RESTRICT,
    ADD CONSTRAINT documents_id_group_key UNIQUE (id, group_id);

-- Both ends of an attachment must belong to the same group.
ALTER TABLE item_documents
    ALTER COLUMN group_id SET NOT NULL,
    DROP CONSTRAINT item_documents_item_id_fkey,
    DROP CONSTRAINT item_documents_document_id_fkey,
    ADD CONSTRAINT item_documents_item_fk FOREIGN KEY (item_id, group_id)
        REFERENCES items (id, group_id) ON DELETE RESTRICT,
    ADD CONSTRAINT item_documents_document_fk FOREIGN KEY (document_id, group_id)
        REFERENCES documents (id, group_id) ON DELETE CASCADE;

CREATE FUNCTION documents_forbid_group_change() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'A document cannot move to another group'
        USING ERRCODE = 'integrity_constraint_violation';
END
$$;

CREATE TRIGGER documents_forbid_group_change
    BEFORE UPDATE OF group_id ON documents
    FOR EACH ROW WHEN (OLD.group_id IS DISTINCT FROM NEW.group_id)
    EXECUTE FUNCTION documents_forbid_group_change();

DROP INDEX documents_recent_idx;
CREATE INDEX documents_recent_idx ON documents (group_id, created_at DESC, id);
