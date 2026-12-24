package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialArea;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class InventoryObservationIndexTest {
    private static final String WORLD = "minecraft:overworld", NETHER = "minecraft:the_nether";
    private static final String STONE = "minecraft:stone", IRON = "minecraft:iron_ingot";
    private static final long NOW = 20_000_000_000L;
    private final MaterialArea a = MaterialArea.create("A", WORLD, 0, 0, 0, 1, 1, 1);
    private final MaterialArea b = MaterialArea.create("B", WORLD, 0, 0, 0, 2, 2, 2);
    private final InventoryQueryWire.Request query = InventoryQueryWire.encode(
            Arrays.asList(a, b), Arrays.asList(a.id, b.id), Arrays.asList(STONE, IRON), true);

    @Test void overlappingAreasAndUpdatesCountOnePhysicalContainer() {
        InventoryObservationIndex index = new InventoryObservationIndex();
        index.observe(WORLD, 0, 0, 0, Map.of(STONE, 64L), NOW - 3);
        index.observe(WORLD, 0, 0, 0, Map.of(STONE, 16L, IRON, 4L), NOW - 2);
        assertFalse(index.observe(WORLD, 0, 0, 0, Map.of(STONE, 99L), NOW - 3));
        index.observe(NETHER, 0, 0, 0, Map.of(STONE, 100L), NOW - 1);
        index.observe(WORLD, 3, 0, 0, Map.of(STONE, 100L), NOW - 1);
        SchematicInventorySnapshot snapshot = index.historical(query, NOW);
        assertEquals(Arrays.asList(16L, 4L), snapshot.counts);
        assertEquals(1, snapshot.locations.size());
        assertEquals(NOW - 2, snapshot.observedSinceNanos);
        assertEquals(SchematicInventorySnapshot.Coverage.HISTORICAL, snapshot.coverage);
        assertFalse(snapshot.isFresh(NOW));
        assertFalse(snapshot.hasCompleteCoverage(NOW));
        assertEquals(0L, snapshot.confirmedCount(0, NOW));
    }

    @Test void emptyInventoryReplacesOldContentsAndResetRemovesHistory() {
        InventoryObservationIndex index = new InventoryObservationIndex();
        index.observe(WORLD, 0, 0, 0, Map.of(STONE, 64L), NOW - 2);
        index.observe(WORLD, 0, 0, 0, Collections.emptyMap(), NOW - 1);
        assertEquals(Arrays.asList(0L, 0L), index.historical(query, NOW).counts);
        index.observe(WORLD, 1, 1, 1, Map.of(IRON, 8L), NOW);
        index.forget(WORLD, 1, 1, 1);
        assertEquals(Arrays.asList(0L, 0L), index.historical(query, NOW).counts);
        index.observe(WORLD, 1, 1, 1, Map.of(IRON, 8L), NOW);
        index.clear();
        assertNull(index.historical(query, NOW));
    }

    @Test void completeNewerPhysicalReadDisprovesOnlyTheMatchingLocation() {
        InventoryObservationIndex index = new InventoryObservationIndex();
        var targets = java.util.Set.of(STONE, IRON);
        for (var source : List.of(SchematicInventorySnapshot.Source.INTEGRATED_SERVER,
                SchematicInventorySnapshot.Source.SERVUX, SchematicInventorySnapshot.Source.VANILLA_NBT)) {
            index.clear();
            index.observe(WORLD, 0, 0, 0, Map.of(), source, NOW - 2);
            assertFalse(index.disprovesLocation(WORLD, 0, 0, 0, targets, NOW - 1));
            index.observe(WORLD, 0, 0, 0, Map.of(IRON, 1L), source, NOW);
            assertFalse(index.disprovesLocation(WORLD, 0, 0, 0, targets, NOW - 1));
            index.observe(WORLD, 0, 0, 0, Map.of(), source, NOW + 1);
            assertTrue(index.disprovesLocation(WORLD, 0, 0, 0, targets, NOW - 1));
            assertFalse(index.disprovesLocation(NETHER, 0, 0, 0, targets, NOW - 1));
            assertFalse(index.disprovesLocation(WORLD, 1, 0, 0, targets, NOW - 1));
        }
        for (var source : List.of(SchematicInventorySnapshot.Source.PASSIVE_CACHE,
                SchematicInventorySnapshot.Source.UNKNOWN)) {
            index.observe(WORLD, 0, 0, 0, Map.of(), source, NOW + 2);
            assertFalse(index.disprovesLocation(WORLD, 0, 0, 0, targets, NOW - 1));
        }
    }

    @Test void boundedIndexEvictsOldestObservation() {
        InventoryObservationIndex index = new InventoryObservationIndex();
        for (int x = 0; x <= InventoryObservationIndex.MAX_CONTAINERS; x++)
            index.observe(WORLD, x, 0, 0, Map.of(STONE, 1L), NOW);
        assertEquals(Arrays.asList(2L, 0L), index.historical(query, NOW).counts);
        assertThrows(IllegalArgumentException.class,
                () -> index.observe(WORLD, 0, 0, 0, Map.of(STONE, -1L), NOW));
    }

    @Test void confirmedSnapshotExpiresAndPartialCannotConfirmCoverage() {
        List<Long> counts = Arrays.asList(32L, 1L);
        SchematicInventorySnapshot complete = new SchematicInventorySnapshot(query,
                SchematicInventorySnapshot.Source.CDA, SchematicInventorySnapshot.Coverage.COMPLETE,
                counts, Collections.emptyList(), false, NOW - 1, NOW);
        SchematicInventorySnapshot partial = new SchematicInventorySnapshot(query,
                SchematicInventorySnapshot.Source.CDA, SchematicInventorySnapshot.Coverage.PARTIAL,
                counts, Collections.emptyList(), false, NOW - 1, NOW);
        assertTrue(complete.hasCompleteCoverage(NOW));
        assertFalse(partial.hasCompleteCoverage(NOW));
        assertEquals(32L, partial.confirmedCount(0, NOW));
        assertFalse(complete.hasCompleteCoverage(NOW + 5_000_000_000L));
        assertEquals(0L, complete.confirmedCount(0, NOW + 5_000_000_000L));
        assertThrows(IllegalArgumentException.class, () -> new SchematicInventorySnapshot(query,
                SchematicInventorySnapshot.Source.PASSIVE_CACHE, SchematicInventorySnapshot.Coverage.COMPLETE,
                counts, Collections.emptyList(), false, NOW, NOW));
    }

    @Test void persistedAgeSurvivesProcessRestartWithoutPersistingNanoTime() {
        InventoryObservationIndex index = new InventoryObservationIndex();
        long wallNow = 1_800_000_000_000L;
        index.observe(WORLD, 0, 0, 0, Map.of(STONE, 64L), NOW - 5_000_000_000L);

        InventoryObservationIndex.PersistentSnapshot saved = index.persistentSnapshot(NOW, wallNow);
        assertEquals(wallNow - 5_000L, saved.observations().get(0).observedAtMillis());

        long restartedNow = 123_456L;
        long restartedWall = wallNow + 2L * 24 * 60 * 60 * 1000;
        InventoryObservationIndex restored = new InventoryObservationIndex();
        assertEquals(1, restored.restorePersistent(saved.observations(), restartedNow, restartedWall));

        SchematicInventorySnapshot historical = restored.historical(query, restartedNow);
        assertEquals(64L, historical.counts.get(0));
        assertEquals(restartedNow - (2L * 24 * 60 * 60 * 1000 + 5_000L) * 1_000_000L,
                historical.observedSinceNanos);
        assertEquals(SchematicInventorySnapshot.Source.HISTORICAL, historical.source);
        assertEquals(SchematicInventorySnapshot.Source.PASSIVE_CACHE,
                restored.persistentSnapshot(restartedNow, restartedWall).observations().get(0).source());
        assertEquals(SchematicInventorySnapshot.Coverage.HISTORICAL, historical.coverage);
        assertFalse(historical.isFresh(restartedNow));
    }

    @Test void expiredAndFuturePersistedObservationsAreDiscarded() {
        long wallNow = 1_800_000_000_000L;
        List<InventoryObservationIndex.PersistedObservation> saved = Arrays.asList(
                new InventoryObservationIndex.PersistedObservation(WORLD, 0, 0, 0,
                        Map.of(STONE, 64L), wallNow - InventoryObservationIndex.MAX_AGE_MILLIS - 1),
                new InventoryObservationIndex.PersistedObservation(WORLD, 1, 0, 0,
                        Map.of(STONE, 32L), wallNow + 1));
        InventoryObservationIndex restored = new InventoryObservationIndex();
        assertEquals(0, restored.restorePersistent(saved, NOW, wallNow));
        assertNull(restored.historical(query, NOW));
    }
    @Test void recordsOriginalSourceAndMarksAggregatedHistorySeparately() {
        InventoryObservationIndex index = new InventoryObservationIndex();
        index.observe(WORLD, 0, 0, 0, Map.of(STONE, 64L),
                SchematicInventorySnapshot.Source.SERVUX, NOW);
        InventoryObservationIndex.PersistentSnapshot saved = index.persistentSnapshot(NOW, 1_800_000_000_000L);
        assertEquals(SchematicInventorySnapshot.Source.SERVUX, saved.observations().get(0).source());
        assertEquals(SchematicInventorySnapshot.Source.HISTORICAL, index.historical(query, NOW).source);
    }

}
