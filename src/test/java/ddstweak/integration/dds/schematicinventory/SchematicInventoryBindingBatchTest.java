package ddstweak.integration.dds.schematicinventory;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryBinding.Mode.AUTO;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryBinding.Mode.MANUAL;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryBinding.Mode.NONE;

final class SchematicInventoryBindingBatchTest {
    @TempDir Path directory;

    @Test void batchStoreUpdateIsImmutableAndAppliesAllModesTogether() throws Exception {
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        String areaA = UUID.randomUUID().toString(), areaB = UUID.randomUUID().toString();
        SchematicInventoryBindingStore original = new SchematicInventoryBindingStore()
                .withBinding(first, new SchematicInventoryBinding(MANUAL, java.util.List.of(areaA)))
                .withBinding(second, new SchematicInventoryBinding(NONE, java.util.List.of()));

        Map<UUID, SchematicInventoryBinding> updates = new LinkedHashMap<>();
        updates.put(first, new SchematicInventoryBinding(AUTO, java.util.List.of()));
        updates.put(second, new SchematicInventoryBinding(MANUAL, java.util.List.of(areaB)));

        Method batch = SchematicInventoryBindingStore.class.getMethod("withBindings", Map.class);
        SchematicInventoryBindingStore updated =
                (SchematicInventoryBindingStore) batch.invoke(original, updates);

        assertEquals(MANUAL, original.get(first).mode);
        assertEquals(NONE, original.get(second).mode);
        assertEquals(AUTO, updated.get(first).mode);
        assertEquals(MANUAL, updated.get(second).mode);
        assertEquals(java.util.List.of(areaB), updated.get(second).areaIds);
    }

    @Test void sessionSaveFailureDoesNotPublishAnyPartOfBatch() throws Exception {
        UUID player = UUID.randomUUID(), first = UUID.randomUUID(), second = UUID.randomUUID();
        SchematicInventoryBindingClient.Session session = new SchematicInventoryBindingClient.Session();
        Object connection = new Object(), world = new Object();
        Path parent = directory.resolve("parent");
        Path file = parent.resolve("bindings.json");
        assertTrue(session.open(connection, world, player, file));
        Files.writeString(parent, "not a directory");

        Map<UUID, SchematicInventoryBinding> updates = Map.of(
                first, new SchematicInventoryBinding(NONE, java.util.List.of()),
                second, new SchematicInventoryBinding(NONE, java.util.List.of()));
        Method batch = SchematicInventoryBindingClient.Session.class.getDeclaredMethod("editAll", Map.class);
        batch.setAccessible(true);

        assertFalse((boolean) batch.invoke(session, updates));
        assertEquals(AUTO, session.get(first).mode);
        assertEquals(AUTO, session.get(second).mode);
        assertEquals("not a directory", Files.readString(parent));
    }
}
