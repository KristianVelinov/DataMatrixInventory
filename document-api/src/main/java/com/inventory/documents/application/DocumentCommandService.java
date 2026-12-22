package com.inventory.documents.application;

import com.inventory.common.auth.Credentials;
import com.inventory.common.auth.GroupId;
import com.inventory.common.error.InvalidValueException;
import com.inventory.common.tx.Transactions;
import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.DocumentContent;
import com.inventory.documents.domain.DocumentId;
import com.inventory.documents.domain.DocumentNotFoundException;
import com.inventory.documents.domain.DocumentType;
import com.inventory.documents.domain.DocumentVersionConflictException;
import com.inventory.documents.domain.ItemId;
import com.inventory.documents.domain.StoredFile;
import com.inventory.documents.domain.UnknownItemException;
import java.io.IOException;
import java.io.InputStream;
import java.lang.System.Logger.Level;
import java.util.List;

public final class DocumentCommandService implements DocumentManagement {

    private static final System.Logger LOG = System.getLogger(DocumentCommandService.class.getName());

    private final Transactions transactions;
    private final DocumentRepository documents;
    private final BlobStore blobs;
    private final ItemDirectory items;
    private final long maxFileBytes;

    public DocumentCommandService(
            Transactions transactions,
            DocumentRepository documents,
            BlobStore blobs,
            ItemDirectory items,
            long maxFileBytes) {
        this.transactions = transactions;
        this.documents = documents;
        this.blobs = blobs;
        this.items = items;
        this.maxFileBytes = maxFileBytes;
    }

    @Override
    public Document addFile(Credentials caller, NewFile upload, InputStream content) throws IOException {
        requireItems(caller, upload.itemIds());
        BlobStore.StoredBlob blob = blobs.store(content, maxFileBytes);
        boolean saved = false;
        try {
            if (blob.sizeBytes() == 0) {
                throw new InvalidValueException("file", "must not be empty");
            }
            Document document = save(
                    caller.group(),
                    upload.type(),
                    upload.title(),
                    new StoredFile(upload.file(), blob.sizeBytes(), blob.sha256(), blob.key()),
                    upload.itemIds());
            saved = true;
            return document;
        } finally {
            // A file without a record could never be found or deleted again.
            if (!saved) {
                discard(blob.key());
            }
        }
    }

    @Override
    public Document addLink(Credentials caller, NewLink link) {
        requireItems(caller, link.itemIds());
        return save(caller.group(), link.type(), link.title(), link.link(), link.itemIds());
    }

    @Override
    public Document update(
            GroupId group, DocumentId id, long expectedVersion, DocumentType type, String title, String url) {
        return transactions.write(() -> {
            Document current = require(group, id);
            if (current.version() != expectedVersion) {
                throw new DocumentVersionConflictException(id);
            }
            Document edited = current.edited(type, title, url);
            if (!edited.equals(current)) {
                documents.update(group, edited);
            }
            return require(group, id);
        });
    }

    @Override
    public void delete(GroupId group, DocumentId id) {
        Document deleted = transactions.write(() -> {
            Document current = require(group, id);
            documents.delete(group, id);
            return current;
        });
        // After the commit: losing the file of a record that still exists would be worse
        // than keeping a file without a record.
        if (deleted.content() instanceof StoredFile file) {
            discard(file.storageKey());
        }
    }

    @Override
    public Document attach(Credentials caller, DocumentId id, ItemId item) {
        GroupId group = caller.group();
        require(group, id);
        requireItems(caller, List.of(item));
        return transactions.write(() -> {
            require(group, id);
            documents.attach(group, id, item);
            return require(group, id);
        });
    }

    @Override
    public Document detach(GroupId group, DocumentId id, ItemId item) {
        return transactions.write(() -> {
            require(group, id);
            documents.detach(group, id, item);
            return require(group, id);
        });
    }

    private Document save(
            GroupId group, DocumentType type, String title, DocumentContent content, List<ItemId> itemIds) {
        return transactions.write(() -> {
            DocumentId id = DocumentId.random();
            documents.insert(group, id, type, title, content);
            itemIds.forEach(item -> documents.attach(group, id, item));
            return require(group, id);
        });
    }

    /** Asked outside any transaction: no database connection waits for another service. */
    private void requireItems(Credentials caller, List<ItemId> itemIds) {
        for (ItemId item : itemIds) {
            if (!items.exists(caller, item)) {
                throw new UnknownItemException(item);
            }
        }
    }

    private Document require(GroupId group, DocumentId id) {
        return documents.findById(group, id).orElseThrow(() -> new DocumentNotFoundException(id));
    }

    private void discard(String storageKey) {
        try {
            blobs.delete(storageKey);
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "Unused file " + storageKey + " could not be removed", e);
        }
    }
}
