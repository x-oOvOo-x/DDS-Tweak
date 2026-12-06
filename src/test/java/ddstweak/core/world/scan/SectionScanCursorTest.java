package ddstweak.core.world.scan;

//#if MC >= 12111
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class SectionScanCursorTest {
    @Test
    void visitsEachSectionExactlyOnceInStableOrder() {
        SectionScanCursor cursor = new SectionScanCursor(-1, 0, 2, 3, 5, 6);
        List<SectionScanCursor.Section> actual = new ArrayList<>();
        while (cursor.hasNext()) actual.add(cursor.next());

        assertEquals(8, actual.size());
        assertEquals(8, actual.stream().distinct().count());
        assertEquals(new SectionScanCursor.Section(-1, 2, 5), actual.get(0));
        assertEquals(new SectionScanCursor.Section(-1, 3, 5), actual.get(1));
        assertEquals(new SectionScanCursor.Section(-1, 2, 6), actual.get(2));
        assertEquals(new SectionScanCursor.Section(0, 3, 6), actual.get(7));
        assertThrows(NoSuchElementException.class, cursor::next);
    }

    @Test
    void nearFirstTraversalVisitsTheOriginBeforeDistantSections() {
        SectionScanCursor cursor = new SectionScanCursor(-2, 2, 0, 0, -2, 2, 0, 0, 0);
        List<SectionScanCursor.Section> sections = new ArrayList<>();
        while (cursor.hasNext()) sections.add(cursor.next());
        assertEquals(25, sections.size());
        assertEquals(25, sections.stream().distinct().count());
        assertEquals(new SectionScanCursor.Section(0, 0, 0), sections.get(0));
        int previousDistance = -1;
        for (SectionScanCursor.Section section : sections) {
            int distance = section.x() * section.x() + section.z() * section.z();
            assertTrue(distance >= previousDistance);
            previousDistance = distance;
        }
    }

    @Test
    void handlesSingleSectionAndEmptyVerticalIntersection() {
        SectionScanCursor single = new SectionScanCursor(0, 0, -4, -4, 1, 1);
        assertEquals(new SectionScanCursor.Section(0, -4, 1), single.next());
        assertFalse(single.hasNext());

        SectionScanCursor empty = new SectionScanCursor(0, 1, 3, 2, 0, 1);
        assertFalse(empty.hasNext());
        assertThrows(NoSuchElementException.class, empty::next);
    }
}
//#endif
