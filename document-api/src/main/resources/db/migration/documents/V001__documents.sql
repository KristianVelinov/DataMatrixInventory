-- The document tables refer to items, which the inventory service owns and creates.
DO $$
BEGIN
    IF to_regclass('items') IS NULL THEN
        RAISE EXCEPTION 'The items table does not exist yet. Start inventory-api once before document-api.';
    END IF;
END $$;

-- Own trigger function, so these tables do not depend on another module's functions.
CREATE FUNCTION documents_set_updated_at() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END
$$;

-- A document is either a file kept in the file storage or a link to an external page.
CREATE TABLE documents (
    id           uuid        PRIMARY KEY,
    type         text        NOT NULL,
    title        text        NOT NULL,

    url          text,

    file_name    text,
    content_type text,
    size_bytes   bigint,
    sha256       text,
    -- where the content is in the file storage; never derived from user input
    storage_key  text        UNIQUE,

    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    version      bigint      NOT NULL DEFAULT 0,

    CONSTRAINT documents_type_known CHECK (type IN
        ('SPECIFICATION', 'MANUAL', 'WARRANTY', 'RECEIPT', 'PHOTO', 'OTHER')),
    CONSTRAINT documents_title_valid CHECK (btrim(title) <> '' AND char_length(title) <= 200),
    CONSTRAINT documents_file_or_link CHECK (
        (url IS NULL     AND num_nulls(file_name, content_type, size_bytes, sha256, storage_key) = 0)
     OR (url IS NOT NULL AND num_nonnulls(file_name, content_type, size_bytes, sha256, storage_key) = 0)),
    CONSTRAINT documents_url_https     CHECK (url ~* '^https://' AND char_length(url) <= 2048),
    CONSTRAINT documents_file_name     CHECK (file_name <> '' AND char_length(file_name) <= 255
                                              AND file_name !~ '[/\\]'),
    CONSTRAINT documents_content_type  CHECK (char_length(content_type) <= 150),
    CONSTRAINT documents_size_positive CHECK (size_bytes > 0),
    CONSTRAINT documents_sha256_format CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    CONSTRAINT documents_storage_key   CHECK (storage_key ~ '^[0-9a-f]{32}$')
);

CREATE INDEX documents_recent_idx ON documents (created_at DESC, id);

CREATE TRIGGER documents_updated_at
    BEFORE UPDATE ON documents
    FOR EACH ROW EXECUTE FUNCTION documents_set_updated_at();

-- Many-to-many: one manual can belong to several items. Owned by the document service.
CREATE TABLE item_documents (
    item_id     text        NOT NULL REFERENCES items (id) ON DELETE RESTRICT,
    document_id uuid        NOT NULL REFERENCES documents (id) ON DELETE CASCADE,
    attached_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (item_id, document_id)
);

CREATE INDEX item_documents_document_idx ON item_documents (document_id);
