package com.inventory.desktop.documents;

import com.inventory.client.model.Document;
import com.inventory.client.model.DocumentType;
import com.inventory.client.model.FileUpload;
import com.inventory.client.model.LinkInput;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.shared.ItemPicker;
import com.inventory.desktop.ui.Dialogs;
import com.inventory.desktop.ui.Fields;
import com.inventory.desktop.ui.FormDialog;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.InputException;
import com.inventory.desktop.ui.Layouts;
import com.inventory.desktop.ui.TransferWindow;
import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;

/** What can be done with documents, wherever they are listed. */
public final class DocumentActions {

    private final Workspace workspace;

    public DocumentActions(Workspace workspace) {
        this.workspace = workspace;
    }

    /** @param itemId an item the new document belongs to, or {@code null} to let the user choose */
    public void upload(String itemId, Consumer<Document> added) {
        FormDialog form = new FormDialog(workspace.window(), "Upload a file", "Upload");
        Label chosenName = new Label("No file chosen");
        File[] chosen = new File[1];
        HBox file = Layouts.row();
        file.getChildren().addAll(Layouts.button("Choose file…", () -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("File to upload");
            File picked = chooser.showOpenDialog(file.getScene().getWindow());
            if (picked != null) {
                chosen[0] = picked;
                chosenName.setText(picked.getName() + " (" + Format.size(picked.length()) + ")");
                file.getScene().getWindow().sizeToScene();
            }
        }), chosenName);
        form.add("file", "File *", file);
        ComboBox<DocumentType> type = form.add("type", "Type *", types(DocumentType.MANUAL));
        TextField title = form.text("title", "Title", null);
        title.setPromptText("The file name if left empty");
        ItemChoice item = itemChoice(form, itemId);

        form.show(workspace.tasks(), () -> {
            if (chosen[0] == null) {
                throw new InputException("file", "Choose the file to upload");
            }
            FileUpload upload =
                    new FileUpload(chosen[0].toPath(), type.getValue(), title.getText(), item.id());
            TransferWindow transfer = new TransferWindow(workspace.window(), "Uploading " + chosen[0].getName());
            return closing(transfer, () -> workspace.client().documents().upload(upload, transfer.progress()));
        }, document -> {
            workspace.notify("Uploaded " + document.title());
            added.accept(document);
        });
    }

    public void addLink(String itemId, Consumer<Document> added) {
        FormDialog form = new FormDialog(workspace.window(), "Add a link", "Add link");
        TextField url = form.text("url", "Web address *", null);
        url.setPromptText("https://…");
        ComboBox<DocumentType> type = form.add("type", "Type *", types(DocumentType.MANUAL));
        TextField title = form.text("title", "Title", null);
        ItemChoice item = itemChoice(form, itemId);

        form.show(workspace.tasks(), () -> {
            String chosen = item.id();
            LinkInput link = new LinkInput(url.getText().strip(), type.getValue(), title.getText(),
                    chosen == null ? List.of() : List.of(chosen));
            return () -> workspace.client().documents().addLink(link);
        }, document -> {
            workspace.notify("Added " + document.title());
            added.accept(document);
        });
    }

    public void edit(Document document, Consumer<Document> saved, Runnable reload) {
        FormDialog form = new FormDialog(workspace.window(), "Edit document", "Save");
        form.onConflict(reload);
        TextField title = form.text("title", "Title", document.title());
        ComboBox<DocumentType> type = form.add("type", "Type *", types(typeOf(document)));
        TextField url = document.isFile() ? null : form.text("url", "Web address *", document.url());
        if (document.isFile()) {
            form.note("The content of a file cannot be replaced. Upload it as a new document instead.");
        }
        form.show(workspace.tasks(), () -> {
            // A type this program does not know is kept unless another one is chosen.
            DocumentType newType = type.getValue();
            if (newType == null) {
                throw new InputException("type", "Choose a type");
            }
            String newTitle = title.getText();
            String address = url == null ? null : url.getText().strip();
            return () -> workspace.client().documents()
                    .update(document.id(), document.version(), newType, newTitle, address);
        }, changed -> {
            workspace.notify("Saved " + changed.title());
            saved.accept(changed);
        });
    }

    public void delete(Document document, Runnable deleted) {
        Dialogs.confirm(workspace.window(),
                "Delete \"" + document.title() + "\"? "
                        + (document.isFile() ? "The stored file is removed. " : "")
                        + "This cannot be undone.",
                "Delete",
                () -> workspace.tasks().act(
                        () -> workspace.client().documents().delete(document.id()),
                        () -> {
                            workspace.notify("Deleted " + document.title());
                            deleted.run();
                        }));
    }

    public void attachToItem(Document document, Consumer<Document> changed) {
        ItemPicker.show(workspace, workspace.window(), item -> attach(document.id(), item.id(), changed));
    }

    public void attachExisting(String itemId, Consumer<Document> changed) {
        DocumentPicker.show(workspace, workspace.window(),
                document -> attach(document.id(), itemId, changed));
    }

    public void detach(String documentId, String itemId, Consumer<Document> changed) {
        workspace.tasks().run(() -> workspace.client().documents().detach(documentId, itemId), document -> {
            workspace.notify("Detached from " + itemId);
            changed.accept(document);
        });
    }

    /** Opens a link in the browser, or a downloaded copy of a file in its program. */
    public void open(Document document) {
        if (!document.isFile()) {
            openLink(document.url());
            return;
        }
        if (!OpenFiles.mayOpen(document.fileName())) {
            Dialogs.confirm(workspace.window(),
                    "Files like \"" + document.fileName() + "\" are not opened directly, because opening "
                            + "one could run a program. You can save it and decide what to do with it.",
                    "Save as…",
                    () -> save(document));
            return;
        }
        TransferWindow transfer = new TransferWindow(workspace.window(), "Opening " + document.fileName());
        workspace.tasks().run(closing(transfer, () -> {
            Path folder = Files.createTempDirectory("inventory-");
            Path copy = folder.resolve(OpenFiles.localName(document.fileName()));
            // Deleted in reverse order of registration: first the file, then its folder.
            folder.toFile().deleteOnExit();
            copy.toFile().deleteOnExit();
            workspace.client().documents().download(document.id(), copy, transfer.progress());
            return copy;
        }), copy -> workspace.openExternally(copy.toUri().toString()));
    }

    public void save(Document document) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save file");
        chooser.setInitialFileName(OpenFiles.localName(document.fileName()));
        File target = chooser.showSaveDialog(workspace.window());
        if (target == null) {
            return;
        }
        TransferWindow transfer = new TransferWindow(workspace.window(), "Saving " + target.getName());
        workspace.tasks().run(closing(transfer, () -> {
            workspace.client().documents().download(document.id(), target.toPath(), transfer.progress());
            return target;
        }), saved -> workspace.notify("Saved " + saved.getName()));
    }

    private void openLink(String url) {
        try {
            if ("https".equalsIgnoreCase(URI.create(url).getScheme())) {
                workspace.openExternally(url);
                return;
            }
        } catch (IllegalArgumentException unusable) {
            // Reported below.
        }
        Dialogs.error(workspace.window(), "Only https links are opened: " + url);
    }

    private void attach(String documentId, String itemId, Consumer<Document> changed) {
        workspace.tasks().run(() -> workspace.client().documents().attach(documentId, itemId), document -> {
            workspace.notify("Attached to " + itemId);
            changed.accept(document);
        });
    }

    private static <T> Callable<T> closing(TransferWindow window, Callable<T> work) {
        return () -> {
            try {
                return work.call();
            } finally {
                Platform.runLater(window::close);
            }
        };
    }

    private static ComboBox<DocumentType> types(DocumentType selected) {
        return Fields.choice(Arrays.asList(DocumentType.values()), selected, Format::word);
    }

    private static DocumentType typeOf(Document document) {
        return Arrays.stream(DocumentType.values())
                .filter(type -> type.name().equals(document.type()))
                .findFirst()
                .orElse(null);
    }

    /** The item of a new document. */
    private interface ItemChoice {
        String id();
    }

    private ItemChoice itemChoice(FormDialog form, String fixed) {
        if (fixed != null) {
            form.add("itemId", "Item", new Label(fixed));
            return () -> fixed;
        }
        String[] chosen = new String[1];
        Label name = new Label("None");
        HBox row = Layouts.row();
        row.getChildren().addAll(
                Layouts.button("Choose item…", () -> ItemPicker.show(workspace, row.getScene().getWindow(), item -> {
                    chosen[0] = item.id();
                    name.setText(item.title() + " (" + item.id() + ")");
                    row.getScene().getWindow().sizeToScene();
                })),
                name);
        form.add("itemId", "Item", row);
        return () -> chosen[0];
    }
}
