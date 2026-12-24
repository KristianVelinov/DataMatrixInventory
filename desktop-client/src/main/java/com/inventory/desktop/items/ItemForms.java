package com.inventory.desktop.items;

import com.inventory.client.model.Item;
import com.inventory.client.model.ItemInput;
import com.inventory.client.model.Placement;
import com.inventory.client.model.Purchase;
import com.inventory.desktop.Workspace;
import com.inventory.desktop.ui.FormDialog;
import com.inventory.desktop.ui.Format;
import com.inventory.desktop.ui.InputException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.function.Consumer;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

/**
 * The forms that create, edit and move items. They only turn text into values; whether a value
 * is allowed is decided by the server.
 */
public final class ItemForms {

    private ItemForms() {
    }

    public static void create(Workspace workspace, Placement placement, String boxLabel, Consumer<Item> saved) {
        FormDialog form = new FormDialog(workspace.window(), "New item", "Create item");
        Fields fields = new Fields(workspace, form, null, placement, boxLabel);
        form.show(workspace.tasks(), () -> {
            ItemInput input = fields.read();
            return () -> workspace.client().items().create(input);
        }, item -> {
            workspace.notify("Created " + item.id() + ". Its label is ready.");
            saved.accept(item);
        });
    }

    /** @param reload opens the form again with the item as it is now */
    static void edit(Workspace workspace, Item item, String boxLabel, Consumer<Item> saved, Runnable reload) {
        FormDialog form = new FormDialog(workspace.window(), "Edit " + item.id(), "Save");
        form.onConflict(reload);
        Fields fields = new Fields(workspace, form, item, item.placement(), boxLabel);
        form.show(workspace.tasks(), () -> {
            ItemInput input = fields.read();
            return () -> workspace.client().items().update(item.id(), item.version(), input);
        }, changed -> {
            workspace.notify("Saved " + changed.id());
            saved.accept(changed);
        });
    }

    public static void move(Workspace workspace, Item item, String boxLabel, Consumer<Item> saved) {
        FormDialog form = new FormDialog(workspace.window(), "Move " + item.id(), "Move");
        PlacementEditor where =
                form.add("placement.location", "Where", new PlacementEditor(workspace, item.placement(), boxLabel));
        form.show(workspace.tasks(), () -> {
            Placement placement = where.placement();
            return () -> workspace.client().items().move(item.id(), placement);
        }, moved -> {
            workspace.notify("Moved " + moved.id());
            saved.accept(moved);
        });
    }

    private static final class Fields {

        private final TextField title;
        private final TextArea description;
        private final TextField category;
        private final TextField manufacturer;
        private final TextField quantity;
        private final TextArea notes;
        private final TextField price;
        private final DatePicker date;
        private final TextField supplier;
        private final TextField url;
        private final PlacementEditor where;

        Fields(Workspace workspace, FormDialog form, Item item, Placement placement, String boxLabel) {
            Purchase purchase = item == null ? null : item.purchase();
            title = form.text("title", "Title *", item == null ? null : item.title());
            description = form.area("description", "Description", item == null ? null : item.description());
            category = form.text("category", "Category", item == null ? null : item.category());
            manufacturer = form.text("manufacturer", "Manufacturer", item == null ? null : item.manufacturer());
            quantity = form.text("quantity", "Quantity *",
                    item == null ? "1" : Integer.toString(item.quantity()));
            notes = form.area("notes", "Notes", item == null ? null : item.notes());
            form.section("Purchase");
            price = form.text("purchase.price", "Total price *",
                    purchase == null ? null : Format.money(purchase.price()));
            price.setPromptText("0 if it cost nothing");
            date = form.add("purchase.date", "Date", datePicker(purchase == null ? null : purchase.date()));
            supplier = form.text("purchase.supplier", "Supplier", purchase == null ? null : purchase.supplier());
            url = form.text("purchase.url", "Web page", purchase == null ? null : purchase.url());
            url.setPromptText("https://…");
            form.section("Placement");
            where = form.add("placement.location", "Where",
                    new PlacementEditor(workspace, placement, boxLabel));
        }

        ItemInput read() {
            return new ItemInput(
                    title.getText(),
                    description.getText(),
                    category.getText(),
                    manufacturer.getText(),
                    wholeNumber(quantity.getText()),
                    notes.getText(),
                    new Purchase(day(date), amount(price.getText()), supplier.getText(), url.getText().strip()),
                    where.placement());
        }

        private static DatePicker datePicker(LocalDate value) {
            DatePicker picker = new DatePicker(value);
            picker.setPromptText("YYYY-MM-DD");
            picker.setMaxWidth(Double.MAX_VALUE);
            picker.setConverter(new StringConverter<>() {
                @Override
                public String toString(LocalDate day) {
                    return Format.text(day);
                }

                @Override
                public LocalDate fromString(String text) {
                    // Text that is no date leaves the value as it was; day() reports it.
                    try {
                        return text == null || text.isBlank() ? null : LocalDate.parse(text.strip());
                    } catch (DateTimeParseException invalid) {
                        return picker.getValue();
                    }
                }
            });
            return picker;
        }

        /** What is typed counts, even if the field has not taken it over yet. */
        private static LocalDate day(DatePicker picker) {
            String text = picker.getEditor().getText();
            if (text == null || text.isBlank()) {
                return null;
            }
            try {
                return LocalDate.parse(text.strip());
            } catch (DateTimeParseException e) {
                throw new InputException("purchase.date", "Write the date as YYYY-MM-DD, such as 2026-03-31");
            }
        }

        private static Integer wholeNumber(String text) {
            if (text.isBlank()) {
                return null;
            }
            try {
                return Integer.valueOf(text.strip());
            } catch (NumberFormatException e) {
                throw new InputException("quantity", "The quantity must be a whole number");
            }
        }

        private static BigDecimal amount(String text) {
            if (text.isBlank()) {
                return null;
            }
            try {
                return new BigDecimal(text.strip().replace(',', '.'));
            } catch (NumberFormatException e) {
                throw new InputException("purchase.price", "The price must be a number such as 12.50");
            }
        }
    }
}
