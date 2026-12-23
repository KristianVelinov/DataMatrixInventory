-- Items can be deleted for good. Their attachments go with them; the documents themselves
-- stay, as they may describe other items too.
ALTER TABLE item_documents
    DROP CONSTRAINT item_documents_item_fk,
    ADD CONSTRAINT item_documents_item_fk FOREIGN KEY (item_id, group_id)
        REFERENCES items (id, group_id) ON DELETE CASCADE;
