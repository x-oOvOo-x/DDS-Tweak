package ddstweak.integration.dds.schematicinventory;

import com.google.gson.JsonParser;
import ddstweak.feature.materialsupply.MaterialArea;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class SchematicInventoryPersistenceTest {
    private static final String WORLD = "minecraft:overworld";
    private static final String STONE = "minecraft:stone";
    private static final String WORLD_ID = UUID.randomUUID().toString();
    private static final String PLAYER_ID = UUID.randomUUID().toString();
    private static final long NOW_NANOS = 20_000_000_000L;
    private static final long NOW_MILLIS = 1_800_000_000_000L;

    @TempDir Path directory;

    @Test void atomicallyRoundTripsWorldScopedHistoryAndRestoresItAsHistorical() throws IOException {
        Path file = directory.resolve("inventory.json");
        InventoryObservationIndex source = new InventoryObservationIndex();
        source.observe(WORLD, 0, 0, 0, Map.of(STONE, 64L), NOW_NANOS - 5_000_000_000L);

        long savedRevision = SchematicInventoryPersistence.save(
                file, WORLD_ID, PLAYER_ID, source, NOW_NANOS, NOW_MILLIS);
        assertEquals(source.revision(), savedRevision);
        assertTrue(Files.isRegularFile(file));
        String savedJson = Files.readString(file);
        assertTrue(savedJson.contains(System.lineSeparator() + "  \"observations\": ["));
        assertTrue(savedJson.endsWith(System.lineSeparator()));
        var root = new JsonParser().parse(savedJson).getAsJsonObject();
        assertEquals(2, root.get("format").getAsInt());
        assertEquals("PASSIVE_CACHE", root.getAsJsonArray("observations").get(0)
                .getAsJsonObject().get("source").getAsString());

        InventoryObservationIndex restored = new InventoryObservationIndex();
        long restartedNanos = 987_654L;
        long restartedMillis = NOW_MILLIS + 60_000L;
        assertFalse(SchematicInventoryPersistence.load(file, WORLD_ID, PLAYER_ID,
                restored, restartedNanos, restartedMillis));

        MaterialArea area = MaterialArea.create("Warehouse", WORLD, 0, 0, 0, 1, 1, 1);
        InventoryQueryWire.Request request = InventoryQueryWire.encode(
                Collections.singletonList(area), Collections.singletonList(area.id),
                Collections.singletonList(STONE), true);
        SchematicInventorySnapshot snapshot = restored.historical(request, restartedNanos);
        assertEquals(64L, snapshot.counts.get(0));
        assertEquals(SchematicInventorySnapshot.Source.HISTORICAL, snapshot.source);
        assertEquals(SchematicInventorySnapshot.Source.PASSIVE_CACHE,
                restored.persistentSnapshot(restartedNanos, restartedMillis).observations().get(0).source());
        assertEquals(SchematicInventorySnapshot.Coverage.HISTORICAL, snapshot.coverage);
        assertFalse(snapshot.isFresh(restartedNanos));
    }

    @Test void rejectsMismatchedIdentityWithoutChangingTheOriginalFile() throws IOException {
        Path file = directory.resolve("inventory.json");
        InventoryObservationIndex source = new InventoryObservationIndex();
        source.observe(WORLD, 0, 0, 0, Map.of(STONE, 64L), NOW_NANOS);
        SchematicInventoryPersistence.save(file, WORLD_ID, PLAYER_ID, source, NOW_NANOS, NOW_MILLIS);
        byte[] original = Files.readAllBytes(file);

        assertThrows(IOException.class, () -> SchematicInventoryPersistence.load(
                file, UUID.randomUUID().toString(), PLAYER_ID,
                new InventoryObservationIndex(), NOW_NANOS, NOW_MILLIS));
        assertArrayEquals(original, Files.readAllBytes(file));
    }

    @Test void rejectsCorruptFileAndLeavesItUntouched() throws IOException {
        Path file = directory.resolve("inventory.json");
        byte[] original = "{broken".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(file, original);

        assertThrows(IOException.class, () -> SchematicInventoryPersistence.load(
                file, WORLD_ID, PLAYER_ID, new InventoryObservationIndex(), NOW_NANOS, NOW_MILLIS));
        assertArrayEquals(original, Files.readAllBytes(file));
    }

    @Test void worldDirectoryIdentityIsStableAndDoesNotExposeTheWorldPath() {
        String first = SchematicInventoryPersistence.worldId("C:/Users/player/saves/World");
        String same = SchematicInventoryPersistence.worldId("C:/Users/player/saves/World");
        String other = SchematicInventoryPersistence.worldId("C:/Users/player/saves/Other");
        assertEquals(first, same);
        assertNotEquals(first, other);
        assertFalse(first.contains("Users"));
    }
    @Test void migratesFormatOneHistoryAsUnknownWithoutInventingItsSource() throws IOException {
        Path file = directory.resolve("legacy-inventory.json");
        String legacy = String.format("{\"format\":1,\"worldId\":\"%s\",\"playerId\":\"%s\",\"savedAt\":%d,"
                + "\"observations\":[{\"dimension\":\"%s\",\"x\":0,\"y\":0,\"z\":0,"
                + "\"observedAt\":%d,\"items\":{\"%s\":64}}]}",
                WORLD_ID, PLAYER_ID, NOW_MILLIS, WORLD, NOW_MILLIS, STONE);
        Files.writeString(file, legacy, java.nio.charset.StandardCharsets.UTF_8);

        InventoryObservationIndex restored = new InventoryObservationIndex();
        assertTrue(SchematicInventoryPersistence.load(file, WORLD_ID, PLAYER_ID,
                restored, NOW_NANOS, NOW_MILLIS));
        assertEquals(SchematicInventorySnapshot.Source.UNKNOWN,
                restored.persistentSnapshot(NOW_NANOS, NOW_MILLIS).observations().get(0).source());
    }

}
