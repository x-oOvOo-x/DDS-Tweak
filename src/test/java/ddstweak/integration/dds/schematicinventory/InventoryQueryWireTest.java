package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialArea;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class InventoryQueryWireTest {
    private final MaterialArea a = MaterialArea.create("A", "minecraft:overworld", 0, 0, 0, 1, 1, 1);
    private final MaterialArea b = MaterialArea.create("B", "minecraft:the_nether", 0, 0, 0, 1, 1, 1);
    private final List<String> items = Arrays.asList("minecraft:stone", "minecraft:iron_ingot");

    @Test void encodesGeometryScopeAndOrderedTargets() {
        InventoryQueryWire.Request request = InventoryQueryWire.encode(Arrays.asList(a, b), Collections.singletonList(b.id), items);
        assertEquals(b.id, request.scope);
        assertEquals(String.join(",", items), request.items);
        assertTrue(request.regions.contains(a.id + ",minecraft:overworld,0,0,0,1,1,1"));
        assertEquals(request, InventoryQueryWire.encode(Arrays.asList(a, b), Collections.singletonList(b.id), items));
        assertNotEquals(request, InventoryQueryWire.encode(Arrays.asList(a, b), Collections.singletonList(a.id), items));
    }

    @Test void nearbyLocationRequestsDoNotCarryOrDependOnMaterialAreas() {
        List<InventoryQueryWire.Request> requests = InventoryQueryWire.encodeNearbyBatches(
                "minecraft:overworld", 12, 4, -8, items);
        assertEquals(1, requests.size());
        InventoryQueryWire.Request nearby = requests.get(0);
        assertTrue(nearby.nearby);
        assertTrue(nearby.locate);
        assertEquals("", nearby.regions);
        assertEquals("", nearby.scope);
        assertTrue(nearby.selectedAreas().isEmpty());
        assertTrue(nearby.contains("minecraft:overworld", 190, 70, -110));
        assertFalse(nearby.contains("minecraft:overworld", 300, 70, 300));
        assertFalse(nearby.contains("minecraft:the_nether", 100, 64, -100));
        assertEquals(nearby, InventoryQueryWire.encodeNearbyBatches(
                "minecraft:overworld", 12, 4, -8, items).get(0));
        assertNotEquals(nearby, InventoryQueryWire.encodeNearbyBatches(
                "minecraft:overworld", 13, 4, -8, items).get(0));
        assertEquals(1, InventoryQueryWire.decodeLocations(nearby, Arrays.asList(3L, 2L),
                "minecraft:overworld,190,70,-110,0:3,1:2", false).size());
    }

    @Test void nearbyLocationBatchesPreserveEveryMaterial() {
        List<String> many = new java.util.ArrayList<>();
        for (int i = 0; i < 129; i++) many.add("test:item_" + i);
        List<InventoryQueryWire.Request> batches = InventoryQueryWire.encodeNearbyBatches(
                "minecraft:overworld", 0, 0, 0, many);
        assertEquals(2, batches.size());
        assertTrue(batches.stream().allMatch(request -> request.nearby && request.locate
                && request.regions.isEmpty() && request.scope.isEmpty()));
        assertEquals(128, batches.get(0).targets.size());
        assertEquals(1, batches.get(1).targets.size());
    }

    @Test void rejectsUnavailableDuplicateAndMalformedInputs() {
        assertThrows(IllegalArgumentException.class, () -> InventoryQueryWire.encode(Arrays.asList(a, b.withEnabled(false)), Collections.singletonList(b.id), items));
        assertThrows(IllegalArgumentException.class, () -> InventoryQueryWire.encode(Arrays.asList(a, b), Arrays.asList(a.id, a.id), items));
        assertThrows(IllegalArgumentException.class, () -> InventoryQueryWire.encode(Arrays.asList(a, b), Collections.singletonList(a.id), Arrays.asList("minecraft:stone", "minecraft:stone")));
        assertThrows(IllegalArgumentException.class, () -> InventoryQueryWire.encode(Collections.singletonList(a), Collections.singletonList(a.id), Collections.singletonList("STONE")));
    }

    @Test void locationRowsMustMatchSelectedPhysicalScopeAndTotals() {
        InventoryQueryWire.Request query = InventoryQueryWire.encode(Arrays.asList(a, b),
                Collections.singletonList(a.id), items, true);
        List<Long> totals = Arrays.asList(4L, 2L);
        String row = "minecraft:overworld,0,0,0,0:4,1:2";
        List<InventoryQueryWire.Location> locations = InventoryQueryWire.decodeLocations(query, totals, row, false);
        assertEquals(1, locations.size());
        assertEquals(4L, locations.get(0).matches.get(0).longValue());
        assertThrows(IllegalArgumentException.class, () -> InventoryQueryWire.decodeLocations(query, totals, row + ";" + row, true));
        assertThrows(IllegalArgumentException.class, () -> InventoryQueryWire.decodeLocations(query, totals, "minecraft:the_nether,0,0,0,0:4", true));
        assertThrows(IllegalArgumentException.class, () -> InventoryQueryWire.decodeLocations(query, totals, "minecraft:overworld,0,0,0,0:5", true));
        assertThrows(IllegalArgumentException.class, () -> InventoryQueryWire.decodeLocations(query, totals, "minecraft:overworld,0,0,0,0:2", false));
        assertEquals(1, InventoryQueryWire.decodeLocations(query, totals, "minecraft:overworld,0,0,0,0:2", true).size());
        InventoryQueryWire.Request statistics = InventoryQueryWire.encode(Arrays.asList(a, b), Collections.singletonList(a.id), items);
        assertNotEquals(statistics, query);
        assertThrows(IllegalArgumentException.class, () -> InventoryQueryWire.decodeLocations(statistics, totals, row, false));
        assertTrue(InventoryQueryWire.decodeLocations(statistics, totals, "", false).isEmpty());
    }

    @Test void locationBatchEncodingPreservesLocateFlagAcrossAllChunks() {
        List<String> many = new java.util.ArrayList<>();
        for (int i = 0; i < 129; i++) many.add("test:item_" + i);
        List<InventoryQueryWire.Request> batches = InventoryQueryWire.encodeBatches(
                Collections.singletonList(a), Collections.singletonList(a.id), many, true);
        assertEquals(2, batches.size());
        assertTrue(batches.stream().allMatch(request -> request.locate));
        assertEquals(128, batches.get(0).targets.size());
        assertEquals(1, batches.get(1).targets.size());
        assertEquals(many.get(0), batches.get(0).targets.get(0));
        assertEquals(many.get(128), batches.get(1).targets.get(0));
    }

    @Test void parsesOnlyExactNonnegativeCountsWithoutIntegerOverflow() {
        assertEquals(Arrays.asList(0L, 3_000_000_000L), InventoryQueryWire.decodeCounts("0,3000000000", 2));
        for (String bad : Arrays.asList("1", "1,2,3", "1,-2", "1,", "1,9223372036854775808"))
            assertThrows(IllegalArgumentException.class, () -> InventoryQueryWire.decodeCounts(bad, 2));
    }
}
