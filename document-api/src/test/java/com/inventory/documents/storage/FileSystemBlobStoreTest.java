package com.inventory.documents.storage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.inventory.documents.application.BlobStore.StoredBlob;
import com.inventory.documents.application.FileTooLargeException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileSystemBlobStoreTest {

    @TempDir
    Path directory;

    @Test
    void storesReadsAndDeletes() throws IOException {
        FileSystemBlobStore store = new FileSystemBlobStore(directory);
        byte[] content = "abc".getBytes(StandardCharsets.US_ASCII);

        StoredBlob blob = store.store(new ByteArrayInputStream(content), 3);

        assertEquals(3, blob.sizeBytes());
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", blob.sha256());
        try (InputStream in = store.open(blob.key())) {
            assertArrayEquals(content, in.readAllBytes());
        }
        store.delete(blob.key());
        store.delete(blob.key());
        assertThrows(NoSuchFileException.class, () -> store.open(blob.key()));
    }

    @Test
    void keepsNothingOfAFileThatIsTooLarge() throws IOException {
        FileSystemBlobStore store = new FileSystemBlobStore(directory);

        assertThrows(FileTooLargeException.class,
                () -> store.store(new ByteArrayInputStream(new byte[100_000]), 99_999));

        try (Stream<Path> files = Files.walk(directory)) {
            assertEquals(0, files.filter(Files::isRegularFile).count());
        }
    }

    @Test
    void keepsNothingOfAnInterruptedUpload() throws IOException {
        FileSystemBlobStore store = new FileSystemBlobStore(directory);
        InputStream broken = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("connection lost");
            }
        };

        assertThrows(IOException.class, () -> store.store(broken, 10));

        try (Stream<Path> files = Files.walk(directory)) {
            assertEquals(0, files.filter(Files::isRegularFile).count());
        }
    }

    @Test
    void neverLeavesItsDirectory() throws IOException {
        FileSystemBlobStore store = new FileSystemBlobStore(directory);

        assertThrows(IllegalArgumentException.class, () -> store.open("../../etc/passwd"));
        assertThrows(IllegalArgumentException.class, () -> store.delete(".."));
    }
}
