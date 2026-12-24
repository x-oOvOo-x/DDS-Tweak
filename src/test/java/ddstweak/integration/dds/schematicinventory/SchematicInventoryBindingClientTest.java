package ddstweak.integration.dds.schematicinventory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryBinding.Mode.*;

final class SchematicInventoryBindingClientTest {
    @TempDir Path directory;
    private final UUID player = UUID.randomUUID(), placement = UUID.randomUUID();
    private final Object connection = new Object(), world = new Object();
    private final SchematicInventoryBindingClient.Session session = new SchematicInventoryBindingClient.Session();
    private final SchematicInventoryBinding none = new SchematicInventoryBinding(NONE, Collections.emptyList());

    @Test void knownWorldPersistsAcrossReopenAndKeepsIndependentWorlds() {
        Path file = SchematicInventoryBindingStore.profilePath(directory, "singleplayer", "world-a", player);
        assertTrue(session.open(connection, world, player, file));
        assertTrue(session.isPersistent());
        assertTrue(session.edit(placement, none));
        session.reset();
        assertTrue(session.open(new Object(), new Object(), player, file));
        assertEquals(NONE, session.get(placement).mode);
        assertTrue(session.open(connection, world, player,
                SchematicInventoryBindingStore.profilePath(directory, "singleplayer", "world-b", player)));
        assertEquals(AUTO, session.get(placement).mode);
    }

    @Test void singleServerProfilePersistsAcrossReconnectAndSeparatesDimensions() {
        Path file = SchematicInventoryBindingClient.profilePath(directory, null, "server-a:25565",
                "minecraft:overworld", player);
        assertTrue(session.open(connection, world, player, file));
        assertTrue(session.isPersistent());
        assertTrue(session.edit(placement, none));
        assertTrue(session.open(new Object(), new Object(), player, file));
        assertEquals(NONE, session.get(placement).mode);
        for (Path other : java.util.List.of(
                SchematicInventoryBindingClient.profilePath(directory, null, "server-b:25565", "minecraft:overworld", player),
                SchematicInventoryBindingClient.profilePath(directory, null, "server-a:25565", "minecraft:the_nether", player))) {
            assertNotEquals(file, other);
            assertTrue(session.open(connection, world, player, other));
            assertEquals(AUTO, session.get(placement).mode);
        }
        assertNull(SchematicInventoryBindingClient.profilePath(directory, null, null, "minecraft:overworld", player));
    }

    @Test void unknownBackendNeverPersistsOrReusesBindingAcrossWorldOrConnectionChanges() {
        assertTrue(session.open(connection, world, player, null));
        assertFalse(session.isPersistent());
        assertTrue(session.edit(placement, none));
        assertTrue(session.open(connection, world, player, null));
        assertEquals(NONE, session.get(placement).mode);
        assertTrue(session.open(connection, new Object(), player, null));
        assertEquals(AUTO, session.get(placement).mode);
        assertTrue(session.edit(placement, none));
        assertTrue(session.open(new Object(), world, player, null));
        assertEquals(AUTO, session.get(placement).mode);
    }

    @Test void unreadableProfileBlocksEditsAndRetainsOriginalFile() throws IOException {
        Path file = directory.resolve("bad.json");
        Files.writeString(file, "{");
        assertFalse(session.open(connection, world, player, file));
        assertNull(session.get(placement));
        assertFalse(session.edit(placement, none));
        assertEquals("{", Files.readString(file));
    }

    @Test void reconciliationPersistsAndUnavailableCatalogDoesNotDeleteBindings() throws IOException {
        Path file = directory.resolve("reconcile.json");
        String area = UUID.randomUUID().toString();
        assertTrue(session.open(connection, world, player, file));
        assertTrue(session.edit(placement, new SchematicInventoryBinding(MANUAL, java.util.List.of(area))));
        assertFalse(session.pruneMissingAreas(null));
        assertEquals(MANUAL, session.get(placement).mode);
        assertFalse(session.pruneMissingAreas(java.util.Set.of(area)));
        assertTrue(session.pruneMissingAreas(java.util.Set.of()));
        assertEquals(NONE, session.get(placement).mode);
        session.reset();
        assertTrue(session.open(connection, world, player, file));
        assertEquals(NONE, session.get(placement).mode);
    }

    @Test void reconciliationSaveFailurePreservesManualBinding() throws IOException {
        Path parent = directory.resolve("reconcile-parent");
        Path file = parent.resolve("bindings.json");
        String area = UUID.randomUUID().toString();
        assertTrue(session.open(connection, world, player, file));
        assertTrue(session.edit(placement, new SchematicInventoryBinding(MANUAL, java.util.List.of(area))));
        Files.delete(file);
        Files.delete(parent);
        Files.writeString(parent, "not a directory");
        assertFalse(session.pruneMissingAreas(java.util.Set.of()));
        assertEquals(MANUAL, session.get(placement).mode);
        assertEquals(java.util.List.of(area), session.get(placement).areaIds);
    }

    @Test void sameHighlightRetriesAfterTemporaryWriteFailure() throws IOException {
        Path parent = directory.resolve("unavailable");
        Path file = parent.resolve("bindings.json");
        var highlight = new SchematicInventoryBindingStore.Highlight(
                placement, java.util.List.of("minecraft:stone"), "minecraft:stone");
        assertTrue(session.open(connection, world, player, file));
        Files.writeString(parent, "not a directory");
        assertFalse(session.rememberHighlight(highlight, 1L));
        assertNull(session.highlight());
        Files.delete(parent);
        assertFalse(session.rememberHighlight(highlight, 5_000_000_000L));
        assertFalse(Files.exists(file));
        assertTrue(session.rememberHighlight(highlight, 5_000_000_001L));
        assertEquals(highlight, SchematicInventoryBindingStore.load(file).highlight());
    }

    @Test void saveFailureDoesNotPublishUnsavedBinding() throws IOException {
        Path parent = directory.resolve("parent");
        Path file = parent.resolve("bindings.json");
        assertTrue(session.open(connection, world, player, file));
        Files.writeString(parent, "not a directory");
        assertFalse(session.edit(placement, none));
        assertEquals(AUTO, session.get(placement).mode);
    }
}
