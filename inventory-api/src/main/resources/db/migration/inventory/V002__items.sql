-- Trigram indexes make substring search fast in any language.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE SEQUENCE item_id_seq MINVALUE 1 MAXVALUE 9999999 NO CYCLE;

CREATE FUNCTION next_item_id() RETURNS text
    LANGUAGE sql VOLATILE AS
$$ SELECT 'A' || lpad(nextval('item_id_seq')::text, 7, '0') $$;

CREATE TABLE items (
    id            text          PRIMARY KEY DEFAULT next_item_id(),
    title         text          NOT NULL,
    description   text,
    category      text,
    manufacturer  text,
    quantity      integer       NOT NULL,
    notes         text,

    -- price is the total paid for the whole quantity
    purchase_date date,
    price         numeric(12, 2) NOT NULL,
    supplier      text,
    purchase_url  text,

    -- an item is either in a box (location comes from the box) or stored on its own
    box_id        text          REFERENCES boxes (id) ON DELETE RESTRICT,
    location      text,

    archived_at   timestamptz,
    created_at    timestamptz   NOT NULL DEFAULT now(),
    updated_at    timestamptz   NOT NULL DEFAULT now(),
    version       bigint        NOT NULL DEFAULT 0,

    search_text   text          NOT NULL GENERATED ALWAYS AS (
        id || ' ' || title
           || ' ' || coalesce(description, '')
           || ' ' || coalesce(category, '')
           || ' ' || coalesce(manufacturer, '')
           || ' ' || coalesce(supplier, '')
           || ' ' || coalesce(location, '')
           || ' ' || coalesce(notes, '')
    ) STORED,

    CONSTRAINT items_id_format             CHECK (id ~ '^A[0-9]{7}$'),
    CONSTRAINT items_title_valid           CHECK (btrim(title) <> '' AND char_length(title) <= 200),
    CONSTRAINT items_quantity_positive     CHECK (quantity > 0),
    -- NaN sorts above every number in PostgreSQL, so it has to be excluded explicitly
    CONSTRAINT items_price_valid           CHECK (price >= 0 AND price <> 'NaN'),
    CONSTRAINT items_one_location          CHECK (box_id IS NULL OR location IS NULL),
    CONSTRAINT items_purchase_url_http     CHECK (purchase_url ~* '^https?://'),
    CONSTRAINT items_description_length    CHECK (char_length(description) <= 4000),
    CONSTRAINT items_category_length       CHECK (char_length(category) <= 100),
    CONSTRAINT items_manufacturer_length   CHECK (char_length(manufacturer) <= 150),
    CONSTRAINT items_notes_length          CHECK (char_length(notes) <= 4000),
    CONSTRAINT items_supplier_length       CHECK (char_length(supplier) <= 150),
    CONSTRAINT items_purchase_url_length   CHECK (char_length(purchase_url) <= 2048),
    CONSTRAINT items_location_length       CHECK (char_length(location) <= 200)
);

CREATE INDEX items_search_idx ON items USING gin (search_text gin_trgm_ops);
CREATE INDEX items_box_idx ON items (box_id) WHERE box_id IS NOT NULL;
CREATE INDEX items_category_idx ON items (lower(category));
CREATE INDEX items_manufacturer_idx ON items (lower(manufacturer));
-- default listing: active items, most recently changed first
CREATE INDEX items_recent_idx ON items (updated_at DESC, id) WHERE archived_at IS NULL;

CREATE TRIGGER items_set_updated_at
    BEFORE UPDATE ON items
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TRIGGER items_forbid_id_change
    BEFORE UPDATE OF id ON items
    FOR EACH ROW WHEN (OLD.id IS DISTINCT FROM NEW.id) EXECUTE FUNCTION forbid_id_change();
