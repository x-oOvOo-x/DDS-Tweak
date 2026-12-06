package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RedstoneScanResultsTest {
    private static RedstoneBlockObservation observation(int x, String dimension) {
        return new RedstoneBlockObservation(dimension, new BlockPos(x, 64, 0), "minecraft:lever",
                Set.of(RedstoneRole.SIGNAL_SOURCE), Map.of("powered", "true"),
                RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE);
    }

    @Test
    void capsResultsAndAllowsSamePositionRefresh() {
        Object world = new Object();
        var buffer = new RedstoneScanResults(world, "minecraft:overworld", 2);
        assertTrue(buffer.put(observation(1, "minecraft:overworld")));
        assertTrue(buffer.put(observation(2, "minecraft:overworld")));
        assertFalse(buffer.put(observation(3, "minecraft:overworld")));
        assertEquals(2, buffer.size());
        assertTrue(buffer.put(observation(1, "minecraft:overworld")));
        assertEquals(2, buffer.snapshot(world, "minecraft:overworld").size());
        assertTrue(buffer.remove(new BlockPos(2, 64, 0)));
        assertTrue(buffer.put(observation(3, "minecraft:overworld")));
        assertEquals(2, buffer.size());
    }

    @Test
    void rankedResultsPreferVisibleBlocksAndThenNearestDistance() {
        Object world = new Object();
        var buffer = new RedstoneScanResults(world, "minecraft:overworld", 2,
                new BlockPos(0, 64, 0));
        assertTrue(buffer.put(observation(1, "minecraft:overworld"), 1));  // hidden, near
        assertTrue(buffer.put(observation(2, "minecraft:overworld"), 1));  // hidden, near
        assertTrue(buffer.put(observation(20, "minecraft:overworld"), 0)); // visible, farther
        assertTrue(buffer.put(observation(10, "minecraft:overworld"), 0)); // visible, nearer
        assertFalse(buffer.put(observation(100, "minecraft:overworld"), 0));
        assertFalse(buffer.put(observation(3, "minecraft:overworld"), 1));
        var ranked = buffer.snapshot(world, "minecraft:overworld");
        assertEquals(2, ranked.size());
        assertEquals(10, ranked.get(0).position().getX());
        assertEquals(20, ranked.get(1).position().getX());
        assertTrue(buffer.put(observation(2, "minecraft:overworld"), 0));
        assertEquals(2, buffer.snapshot(world, "minecraft:overworld").get(0).position().getX());
    }

    @Test
    void rankingReplacesWorstWithoutDuplicatesAfterManyInsertions() {
        Object world = new Object();
        var results = new RedstoneScanResults(world, "minecraft:overworld", 16,
                new BlockPos(0, 64, 0));
        for (int x = 200; x >= 1; x--) {
            assertTrue(results.put(observation(x, "minecraft:overworld"), 0),
                    "Every nearer candidate replaces the current farthest");
        }
        assertEquals(16, results.size());
        var positions = results.snapshot(world, "minecraft:overworld");
        for (int i = 0; i < positions.size(); i++) {
            assertEquals(i + 1, positions.get(i).position().getX());
        }
        assertTrue(results.put(observation(8, "minecraft:overworld"), 1));
        assertEquals(16, results.size());
        assertEquals(8, results.snapshot(world, "minecraft:overworld").get(15).position().getX(),
                "An updated position must not remain in the old rank");
        assertTrue(results.remove(new BlockPos(8, 64, 0)));
        assertEquals(15, results.size());
    }

    @Test
    void neverExposesOldWorldOrOtherDimensions() {
        Object world = new Object();
        var buffer = new RedstoneScanResults(world, "minecraft:overworld", 2);
        assertFalse(buffer.put(observation(1, "minecraft:the_nether")));
        assertTrue(buffer.put(observation(1, "minecraft:overworld")));
        assertTrue(buffer.snapshot(new Object(), "minecraft:overworld").isEmpty());
        assertTrue(buffer.snapshot(world, "minecraft:the_nether").isEmpty());
        assertEquals(1, buffer.snapshot(world, "minecraft:overworld").size());
        buffer.invalidate();
        assertTrue(buffer.snapshot(world, "minecraft:overworld").isEmpty());
        assertFalse(buffer.put(observation(2, "minecraft:overworld")));
    }

    @Test
    void snapshotIsImmutableAndLimitsAreValidated() {
        Object world = new Object();
        assertThrows(IllegalArgumentException.class, () -> new RedstoneScanResults(world, "minecraft:overworld", 0));
        assertThrows(IllegalArgumentException.class, () ->
                new RedstoneScanResults(world, "minecraft:overworld", RedstoneScanResults.MAX_RESULTS + 1));
        var buffer = new RedstoneScanResults(world, "minecraft:overworld", 1);
        buffer.put(observation(1, "minecraft:overworld"));
        var snapshot = buffer.snapshot(world, "minecraft:overworld");
        assertThrows(UnsupportedOperationException.class, () -> snapshot.clear());
        buffer.remove(new BlockPos(1, 64, 0));
        assertEquals(1, snapshot.size());
    }
}
//#endif
