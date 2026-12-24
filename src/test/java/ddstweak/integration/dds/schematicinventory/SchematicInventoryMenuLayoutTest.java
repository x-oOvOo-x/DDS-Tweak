package ddstweak.integration.dds.schematicinventory;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryMenuLayout.Rect;

final class SchematicInventoryMenuLayoutTest {
    private List<Rect> nativeMenu() {
        List<Rect> rows = new ArrayList<>();
        for (int y : new int[]{30, 52, 74, 118, 140, 162})
            rows.add(new Rect(12, y, 92, 20));
        for (int y : new int[]{30, 52, 118, 140, 162})
            rows.add(new Rect(124, y, 92, 20));
        rows.add(new Rect(234, 30, 92, 20));
        rows.add(new Rect(12, 348, 100, 20));
        return rows;
    }

    @Test void prefersBelowSelectionModeAndMatchesNativeWidth() {
        List<Rect> rows = nativeMenu();
        assertEquals(new Rect(12, 184, 92, 20),
                SchematicInventoryMenuLayout.find(640, 374, 58, rows));
    }

    @Test void followsOtherModsAndDoesNotOverlapLateButtons() {
        List<Rect> rows = nativeMenu();
        rows.add(new Rect(12, 184, 92, 20));
        Rect result = SchematicInventoryMenuLayout.find(640, 374, 58, rows);
        assertEquals(new Rect(12, 206, 92, 20), result);
        assertTrue(rows.stream().noneMatch(result::overlaps));
    }

    @Test void compactScreenUsesFreeSpaceAndLongTranslationFits() {
        List<Rect> rows = nativeMenu();
        Rect result = SchematicInventoryMenuLayout.find(340, 210, 112, rows);
        assertNotNull(result);
        assertTrue(result.width() >= 112);
        assertTrue(result.x() + result.width() <= 328);
        assertTrue(result.y() + result.height() <= 184);
        assertTrue(rows.stream().noneMatch(result::overlaps));
    }

    @Test void fullyOccupiedOrTooNarrowNeverReturnsOverlappingButton() {
        assertNull(SchematicInventoryMenuLayout.find(100, 200, 90, List.of()));
        assertNull(SchematicInventoryMenuLayout.find(200, 200, 60,
                List.of(new Rect(12, 30, 176, 144))));
    }
}
