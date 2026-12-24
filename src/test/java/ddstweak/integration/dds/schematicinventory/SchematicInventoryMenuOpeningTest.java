package ddstweak.integration.dds.schematicinventory;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SchematicInventoryMenuOpeningTest {
    private final Object server = new Object();
    private final UUID player = UUID.randomUUID();
    private final String dimension = "minecraft:overworld";
    private final SchematicInventoryMenuOpening<String> opening = new SchematicInventoryMenuOpening<>();

    @Test void matchingOpeningIsAvailableImmediatelyAndOnlyOnce() {
        opening.publish(server, player, dimension, 1, 90, "mapped", 100);
        assertEquals("mapped", opening.take(server, player, dimension, 1, 90, 100));
        assertNull(opening.take(server, player, dimension, 1, 90, 101));
    }

    @Test void wrongSessionPlayerDimensionMenuOrSizeCannotConsumeOpening() {
        opening.publish(server, player, dimension, 1, 90, "mapped", 100);
        assertNull(opening.take(new Object(), player, dimension, 1, 90, 101));
        assertNull(opening.take(server, UUID.randomUUID(), dimension, 1, 90, 101));
        assertNull(opening.take(server, player, "minecraft:the_nether", 1, 90, 101));
        assertNull(opening.take(server, player, dimension, 2, 90, 101));
        assertNull(opening.take(server, player, dimension, 1, 63, 101));
        assertEquals("mapped", opening.take(server, player, dimension, 1, 90, 101));
    }

    @Test void aNewOpeningReplacesThePreviousAndExpiredOpeningIsNotUsed() {
        opening.publish(server, player, dimension, 1, 90, "old", 100);
        opening.publish(server, player, dimension, 2, 90, "new", 101);
        assertNull(opening.take(server, player, dimension, 1, 90, 102));
        assertEquals("new", opening.take(server, player, dimension, 2, 90, 102));
        opening.publish(server, player, dimension, 2, 90, "expired", 200);
        assertNull(opening.take(server, player, dimension, 2, 90, 200 + SchematicInventoryMenuOpening.MAX_AGE));
        opening.publish(server, player, dimension, 2, 90, "cleared", 300);
        opening.clear();
        assertNull(opening.take(server, player, dimension, 2, 90, 301));
    }

    @Test void consumedMenuIdCanBeReusedWithoutReusingItsProvenance() {
        opening.publish(server, player, dimension, 1, 63, "first container", 100);
        assertEquals("first container", opening.take(server, player, dimension, 1, 63, 101));
        assertNull(opening.take(server, player, dimension, 1, 63, 102));
        opening.publish(server, player, dimension, 1, 63, "second container", 103);
        assertEquals("second container", opening.take(server, player, dimension, 1, 63, 104));
        assertNull(opening.take(server, player, dimension, 1, 63, 105));
    }
}
