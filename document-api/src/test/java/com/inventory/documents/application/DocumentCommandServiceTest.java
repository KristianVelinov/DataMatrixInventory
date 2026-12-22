package com.inventory.documents.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.inventory.common.auth.Credentials;
import com.inventory.common.auth.GroupId;
import com.inventory.common.tx.Transactions;
import com.inventory.documents.domain.Document;
import com.inventory.documents.domain.DocumentContent;
import com.inventory.documents.domain.DocumentId;
import com.inventory.documents.domain.DocumentType;
import com.inventory.documents.domain.FileDescription;
import com.inventory.documents.domain.ItemId;
import com.inventory.documents.domain.UnknownItemException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** The rules that keep file storage and database in step. */
class DocumentCommandServiceTest {

    private static final Credentials CALLER = new Credentials("token", new GroupId(new UUID(0, 1)));

    private final List<String> storage = new ArrayList<>();

    private final BlobStore blobs = new BlobStore() {
        @Override
        public StoredBlob store(InputStream content, long maxBytes) throws IOException {
            byte[] bytes = content.readAllBytes();
            storage.add("stored");
            return new StoredBlob("0".repeat(32), bytes.length, "0".repeat(64));
        }

        @Override
        public InputStream open(String key) {
            throw new AssertionError();
        }

        @Override
        public void delete(String key) {
            storage.add("deleted");
        }
    };

    @Test
    void removesTheFileWhenTheRecordCannotBeSaved() {
        DocumentCommandService service = service((caller, id) -> true);

        assertThrows(IllegalStateException.class,
                () -> service.addFile(CALLER, upload(), new ByteArrayInputStream(new byte[] {1})));

        assertEquals(List.of("stored", "deleted"), storage);
    }

    @Test
    void storesNothingForAnUnknownItem() {
        DocumentCommandService service = service((caller, id) -> false);

        assertThrows(UnknownItemException.class,
                () -> service.addFile(CALLER, upload(), new ByteArrayInputStream(new byte[] {1})));

        assertEquals(List.of(), storage);
    }

    private static NewFile upload() {
        return new NewFile(new FileDescription("a.pdf", null), DocumentType.MANUAL, null,
                List.of(new ItemId("A0000001")));
    }

    /** A service whose database refuses every write. */
    private DocumentCommandService service(ItemDirectory items) {
        DocumentRepository failing = new DocumentRepository() {
            @Override
            public Optional<Document> findById(GroupId group, DocumentId id) {
                return Optional.empty();
            }

            @Override
            public void insert(GroupId group, DocumentId id, DocumentType type, String title, DocumentContent content) {
                throw new IllegalStateException("database down");
            }

            @Override
            public void update(GroupId group, Document document) {
                throw new AssertionError();
            }

            @Override
            public void delete(GroupId group, DocumentId id) {
                throw new AssertionError();
            }

            @Override
            public void attach(GroupId group, DocumentId document, ItemId item) {
                throw new AssertionError();
            }

            @Override
            public void detach(GroupId group, DocumentId document, ItemId item) {
                throw new AssertionError();
            }
        };
        Transactions direct = new Transactions() {
            @Override
            public <T> T write(Supplier<T> work) {
                return work.get();
            }

            @Override
            public <T> T read(Supplier<T> work) {
                return work.get();
            }
        };
        return new DocumentCommandService(direct, failing, blobs, items, 1024);
    }
}
