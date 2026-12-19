-- Detects concurrent edits of a box, as for items.
ALTER TABLE boxes ADD COLUMN version bigint NOT NULL DEFAULT 0;

-- Boxes are listed by name.
CREATE INDEX boxes_name_idx ON boxes (name, id);
