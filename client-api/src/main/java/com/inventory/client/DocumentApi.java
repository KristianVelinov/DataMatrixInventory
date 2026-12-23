package com.inventory.client;

import com.inventory.client.model.Document;
import com.inventory.client.model.DocumentPage;
import com.inventory.client.model.DocumentQuery;
import com.inventory.client.model.DocumentType;
import com.inventory.client.model.FileUpload;
import com.inventory.client.model.LinkInput;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** The documents of the selected group. */
public final class DocumentApi {

    private static final String BASE = "/api/v1/documents";

    private final Transport documents;

    DocumentApi(Transport documents) {
        this.documents = documents;
    }

    public DocumentPage search(DocumentQuery query) {
        return documents.get(Query.of(BASE)
                .add("q", query.text())
                .add("type", query.type())
                .add("itemId", query.itemId())
                .add("page", query.page())
                .add("size", query.size())
                .toString(), DocumentPage.class);
    }

    public Document get(String id) {
        return documents.get(path(id), Document.class);
    }

    /** @throws IOException if the local file cannot be read */
    public Document upload(FileUpload upload, Progress progress) throws IOException {
        Path file = upload.file();
        if (!Files.isRegularFile(file) || !Files.isReadable(file)) {
            throw new IOException("Cannot read the file " + file);
        }
        String path = Query.of(BASE + "/files")
                .add("fileName", file.getFileName())
                .add("type", upload.type())
                .add("title", upload.title())
                .add("itemId", upload.itemId())
                .toString();
        return documents.postFile(path, file, contentType(file), progress, Document.class);
    }

    public Document addLink(LinkInput link) {
        return documents.post(BASE + "/links", link, Document.class);
    }

    /** @param url the new address of a link; {@code null} for a file */
    public Document update(String id, long version, DocumentType type, String title, String url) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("version", version);
        body.put("type", type);
        body.put("title", title);
        body.put("url", url);
        return documents.put(path(id), body, Document.class);
    }

    public void delete(String id) {
        documents.delete(path(id));
    }

    public Document attach(String id, String itemId) {
        return documents.put(path(id) + "/items/" + Query.segment(itemId), null, Document.class);
    }

    public Document detach(String id, String itemId) {
        return documents.delete(path(id) + "/items/" + Query.segment(itemId), Document.class);
    }

    public void download(String id, Path target, Progress progress) throws IOException {
        documents.download(path(id) + "/content", target, progress);
    }

    private static String path(String id) {
        return BASE + "/" + Query.segment(id);
    }

    /** What the system thinks the file is; the server treats it only as a hint. */
    private static String contentType(Path file) {
        try {
            String type = Files.probeContentType(file);
            if (type != null && type.matches("[\\w.+-]+/[\\w.+-]+")) {
                return type;
            }
        } catch (IOException unknown) {
            // Fall through to the general type.
        }
        return "application/octet-stream";
    }
}
