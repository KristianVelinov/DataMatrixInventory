package com.inventory.common.auth;

import com.inventory.common.config.Config;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.locks.LockSupport;

/**
 * The shared secret between our own services. Set {@code SERVICE_KEY} to the same value for
 * each, or let them share a generated file ({@code SERVICE_KEY_FILE}).
 */
public final class ServiceKey {

    private static final int MIN_LENGTH = 24;

    private ServiceKey() {
    }

    public static String load(Config config) {
        String configured = config.get("SERVICE_KEY", "").strip();
        if (!configured.isEmpty()) {
            // Sent in an HTTP header, so printable ASCII only.
            if (configured.length() < MIN_LENGTH || !configured.matches("[\\x21-\\x7e]+")) {
                throw new IllegalStateException(
                        "SERVICE_KEY must be at least " + MIN_LENGTH + " characters without spaces");
            }
            return configured;
        }
        return fromFile(Path.of(config.get("SERVICE_KEY_FILE", "data/service.key")).toAbsolutePath());
    }

    private static String fromFile(Path file) {
        try {
            createIfMissing(file);
            // Another service may be writing it at this very moment.
            for (int attempt = 0; attempt < 50; attempt++) {
                String key = Files.readString(file, StandardCharsets.US_ASCII).strip();
                if (key.length() >= MIN_LENGTH) {
                    return key;
                }
                LockSupport.parkNanos(Duration.ofMillis(20).toNanos());
            }
            throw new IllegalStateException("The service key file is incomplete; delete it and restart: " + file);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot use the service key file " + file, e);
        }
    }

    private static void createIfMissing(Path file) throws IOException {
        if (Files.exists(file)) {
            return;
        }
        Files.createDirectories(file.getParent());
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        try {
            // Readable by its owner only, where the file system has such permissions.
            if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                Files.createFile(file, PosixFilePermissions.asFileAttribute(
                        PosixFilePermissions.fromString("rw-------")));
            } else {
                Files.createFile(file);
            }
            Files.writeString(file, Base64.getUrlEncoder().withoutPadding().encodeToString(random),
                    StandardCharsets.US_ASCII);
        } catch (FileAlreadyExistsException e) {
            // Another service created it first: use theirs.
        }
    }
}
