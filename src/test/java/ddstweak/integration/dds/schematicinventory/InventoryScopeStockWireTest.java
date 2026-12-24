package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialArea;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class InventoryScopeStockWireTest {
    private final MaterialArea area = MaterialArea.create("A", "minecraft:overworld", 0, 0, 0, 1, 1, 1);

    @Test void optionalFullStockMustMatchOriginalCounts() {
        var request = InventoryQueryWire.encode(List.of(area), List.of(area.id), List.of("minecraft:stone"));
        var snapshot = new SchematicInventorySnapshot(request, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.PARTIAL, List.of(32L), List.of(), false, 1, 2);
        var stock = InventoryScopeStock.validated(snapshot,
                InventoryScopeStock.decode("minecraft:stone,32;minecraft:dirt,64"));
        assertNotNull(stock);
        assertEquals(64L, stock.counts.get("minecraft:dirt"));
        assertEquals(SchematicInventorySnapshot.Coverage.PARTIAL, stock.coverage);
        assertNull(InventoryScopeStock.validated(snapshot, Map.of("minecraft:stone", 31L)));
        assertNull(InventoryScopeStock.validated(snapshot, null));
        assertNull(InventoryScopeStock.validated(snapshot, Map.of()));
    }

    @Test void emptyAndMalformedPayloadsAreDistinct() {
        assertTrue(InventoryScopeStock.decode("").isEmpty());
        for (String text : List.of("!", "minecraft:stone,0", "minecraft:stone,-1",
                "minecraft:stone,1;minecraft:stone,2", "minecraft:stone,1;", "bad,1",
                "minecraft:stone,9999999999999999999", "x".repeat(24001)))
            assertThrows(IllegalArgumentException.class, () -> InventoryScopeStock.decode(text));
    }
}
