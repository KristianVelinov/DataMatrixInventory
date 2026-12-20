package com.inventory.api.item.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.inventory.api.box.BoxDirectory;
import com.inventory.api.box.BoxId;
import com.inventory.api.box.UnknownBoxException;
import com.inventory.api.item.domain.Item;
import com.inventory.api.item.domain.ItemDetails;
import com.inventory.api.item.domain.ItemId;
import com.inventory.api.item.domain.ItemNotFoundException;
import com.inventory.api.item.domain.ItemVersionConflictException;
import com.inventory.api.item.domain.Placement;
import com.inventory.api.item.domain.Purchase;
import com.inventory.api.label.LabelNotifier;
import com.inventory.common.auth.GroupId;
import com.inventory.common.error.InvalidValueException;
import com.inventory.common.tx.Transactions;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** Business rules, tested with in-memory stand-ins and no database. */
class ItemCommandServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-28T12:00:00Z");
    private static final BoxId BOX = new BoxId("B0000001");
    private static final GroupId GROUP = new GroupId(new UUID(0, 1));
    private static final GroupId OTHER_GROUP = new GroupId(new UUID(0, 2));
    /** Only {@link #GROUP} has the box. */
    private static final BoxDirectory BOXES = (group, id) -> group.equals(GROUP) && id.equals(BOX);

    private final InMemoryItems repository = new InMemoryItems();
    private int lastId;
    private final List<String> labelled = new ArrayList<>();
    private final List<String> unlabelled = new ArrayList<>();
    private final ItemManagement service = new ItemCommandService(
            new DirectTransactions(),
            repository,
            () -> new ItemId("A%07d".formatted(++lastId)),
            BOXES,
            Clock.fixed(NOW, ZoneOffset.UTC),
            new RecordingLabels(labelled, unlabelled));

    @Test
    void createsWithGeneratedIds() {
        assertEquals("A0000001", service.create(GROUP, details("first", null)).id().value());
        assertEquals("A0000002", service.create(GROUP, details("second", BOX)).id().value());
    }

    @Test
    void requestsALabelOnlyForCreatedItems() {
        Item item = service.create(GROUP, details("x", null));
        service.archive(GROUP, item.id());
        assertThrows(UnknownBoxException.class,
                () -> service.create(GROUP, details("y", new BoxId("B0000099"))));

        assertEquals(List.of("A0000001"), labelled);
    }

    @Test
    void refusesUnknownBoxesWithoutUsingAnId() {
        BoxId missing = new BoxId("B0000099");

        assertThrows(UnknownBoxException.class, () -> service.create(GROUP, details("x", missing)));

        assertEquals(0, lastId);
        Item item = service.create(GROUP, details("x", null));
        assertThrows(UnknownBoxException.class, () -> service.move(GROUP, item.id(), Placement.inBox(missing)));
        assertThrows(UnknownBoxException.class,
                () -> service.update(GROUP, item.id(), item.version(), details("x", missing)));
    }

    @Test
    void refusesStaleUpdates() {
        Item item = service.create(GROUP, details("old", null));
        Item updated = service.update(GROUP, item.id(), 0, details("new", null));

        assertEquals(1, updated.version());
        assertThrows(ItemVersionConflictException.class,
                () -> service.update(GROUP, item.id(), 0, details("stale", null)));
    }

    @Test
    void doesNotWriteWhenNothingChanges() {
        Item item = service.create(GROUP, details("same", null));

        assertSame(repository.findById(GROUP, item.id()).orElseThrow(),
                service.update(GROUP, item.id(), 0, details("same", null)));
        assertEquals(0, service.restore(GROUP, item.id()).version());
    }

    @Test
    void archivesUsingTheClock() {
        Item item = service.create(GROUP, details("x", null));

        assertEquals(NOW, service.archive(GROUP, item.id()).archivedAt());
        assertEquals(1, service.archive(GROUP, item.id()).version());
        assertEquals(null, service.restore(GROUP, item.id()).archivedAt());
    }

    @Test
    void refusesFuturePurchaseDates() {
        LocalDate today = LocalDate.of(2026, 11, 28);
        Item item = service.create(GROUP, boughtOn(today));

        assertEquals("purchase.date", assertThrows(InvalidValueException.class,
                () -> service.create(GROUP, boughtOn(today.plusDays(1)))).field());
        assertThrows(InvalidValueException.class,
                () -> service.update(GROUP, item.id(), item.version(), boughtOn(today.plusDays(1))));
        assertEquals(1, lastId, "a refused item must not use an ID");
    }

    @Test
    void todayFollowsTheClocksTimeZone() {
        // 22:30 UTC on the 28th is already the 29th at UTC+2.
        Clock night = Clock.fixed(Instant.parse("2026-11-28T22:30:00Z"), ZoneOffset.ofHours(2));
        ItemManagement local = new ItemCommandService(
                new DirectTransactions(), repository, () -> new ItemId("A0000009"), BOXES, night,
                new RecordingLabels(labelled, unlabelled));

        local.create(GROUP, boughtOn(LocalDate.of(2026, 11, 29)));

        assertThrows(InvalidValueException.class, () -> local.create(GROUP, boughtOn(LocalDate.of(2026, 11, 30))));
    }

    @Test
    void anotherGroupSeesNeitherItemsNorBoxes() {
        Item item = service.create(GROUP, details("mine", null));

        assertThrows(ItemNotFoundException.class, () -> service.archive(OTHER_GROUP, item.id()));
        assertThrows(ItemNotFoundException.class,
                () -> service.update(OTHER_GROUP, item.id(), 0, details("theirs", null)));
        assertThrows(UnknownBoxException.class, () -> service.create(OTHER_GROUP, details("y", BOX)));
    }

    @Test
    void deletesActiveAndArchivedItemsAndTheirLabels() {
        Item active = service.create(GROUP, details("active", BOX));
        Item archived = service.create(GROUP, details("archived", null));
        service.archive(GROUP, archived.id());

        service.delete(GROUP, active.id());
        service.delete(GROUP, archived.id());

        assertEquals(List.of("A0000001", "A0000002"), unlabelled);
        assertThrows(ItemNotFoundException.class, () -> service.archive(GROUP, active.id()));
    }

    @Test
    void aRefusedDeletionKeepsTheItemAndItsLabel() {
        Item item = service.create(GROUP, details("mine", null));

        assertThrows(ItemNotFoundException.class, () -> service.delete(OTHER_GROUP, item.id()));
        assertThrows(ItemNotFoundException.class, () -> service.delete(GROUP, new ItemId("A0000404")));

        assertTrue(repository.findById(GROUP, item.id()).isPresent());
        assertEquals(List.of(), unlabelled);
    }

    @Test
    void reportsMissingItems() {
        assertThrows(ItemNotFoundException.class, () -> service.archive(GROUP, new ItemId("A0000404")));
    }

    private static ItemDetails details(String title, BoxId box) {
        return new ItemDetails(title, null, null, null, 1, null,
                new Purchase(null, BigDecimal.ONE, null, null), box == null ? null : Placement.inBox(box));
    }

    private static ItemDetails boughtOn(LocalDate date) {
        return new ItemDetails("x", null, null, null, 1, null,
                new Purchase(date, BigDecimal.ONE, null, null), null);
    }

    private record RecordingLabels(List<String> created, List<String> removals) implements LabelNotifier {
        @Override
        public void created(String id) {
            created.add(id);
        }

        @Override
        public void removed(String id) {
            removals.add(id);
        }
    }

    private static final class DirectTransactions implements Transactions {
        @Override
        public <T> T write(Supplier<T> work) {
            return work.get();
        }

        @Override
        public <T> T read(Supplier<T> work) {
            return work.get();
        }
    }

    private static final class InMemoryItems implements ItemRepository {
        private final Map<ItemId, Item> rows = new HashMap<>();
        private final Map<ItemId, GroupId> owners = new HashMap<>();

        @Override
        public Optional<Item> findById(GroupId group, ItemId id) {
            return group.equals(owners.get(id)) ? Optional.of(rows.get(id)) : Optional.empty();
        }

        @Override
        public Item insert(GroupId group, ItemId id, ItemDetails details) {
            Item item = new Item(id, details, null, NOW, NOW, 0);
            rows.put(id, item);
            owners.put(id, group);
            return item;
        }

        @Override
        public boolean delete(GroupId group, ItemId id) {
            if (!owners.remove(id, group)) {
                return false;
            }
            rows.remove(id);
            return true;
        }

        @Override
        public Item update(GroupId group, Item item) {
            if (rows.get(item.id()).version() != item.version()) {
                throw new ItemVersionConflictException(item.id());
            }
            Item saved = new Item(item.id(), item.details(), item.archivedAt(),
                    item.createdAt(), NOW, item.version() + 1);
            rows.put(item.id(), saved);
            return saved;
        }
    }
}
