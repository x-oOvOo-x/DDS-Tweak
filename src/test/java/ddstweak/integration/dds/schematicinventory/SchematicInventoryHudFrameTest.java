package ddstweak.integration.dds.schematicinventory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SchematicInventoryHudFrameTest {
    @Test void onlyPositiveRowsAreRenderedAndCountsStayFrozenWithinFrame() {
        var frame = new SchematicInventoryHudFrame<String>();
        var rows = List.of("grass", "concrete", "glass", "soul_sand", "blue_ice");
        Map<String, Long> missing = new LinkedHashMap<>();
        missing.put("grass", -123L);
        missing.put("concrete", 0L);
        missing.put("glass", 2L);
        missing.put("soul_sand", 2L);
        missing.put("blue_ice", 1L);

        assertEquals(List.of("glass", "soul_sand", "blue_ice"), frame.select(rows, 5, missing::get));
        assertEquals(2, frame.count("glass", -10));
        missing.put("glass", 0L);
        assertEquals(2, frame.count("glass", 0), "Drawing must use the same shortage as row selection");
        missing.put("grass", 1L);
        assertEquals(List.of("grass", "soul_sand"), frame.select(rows, 2, missing::get));
        assertEquals(1, frame.count("grass", -123));
        assertEquals(2, frame.count("soul_sand", 0));
        missing.replaceAll((item, count) -> 0L);
        assertTrue(frame.select(rows, 5, missing::get).isEmpty());
    }

    @Test void filtersReplacementRowsBeforeLayoutWithoutChangingTheirOrder() {
        var frame = new SchematicInventoryHudFrame<String>();
        var replacement = List.of("grass", "blue_ice", "glass", "concrete", "soul_sand");
        var shortage = Map.of("grass", -123L, "blue_ice", -63L, "glass", 2L,
                "concrete", 0L, "soul_sand", 2L);
        assertEquals(List.of("glass", "soul_sand"), frame.select(replacement, 2, shortage::get));
        assertEquals(2, frame.count("glass", 0));
        assertEquals(2, frame.count("soul_sand", -1));
        assertEquals(5, replacement.size());
    }

    @Test void countSaturatesAndClearingRestoresNativeFallback() {
        var frame = new SchematicInventoryHudFrame<String>();
        assertEquals(List.of("stone"), frame.select(List.of("stone"), 1, entry -> Long.MAX_VALUE));
        assertEquals(Integer.MAX_VALUE, frame.count("stone", -1));
        frame.clear();
        assertEquals(7, frame.count("stone", 7));
        assertTrue(frame.select(List.of("stone"), 0, entry -> 1L).isEmpty());
    }
}
