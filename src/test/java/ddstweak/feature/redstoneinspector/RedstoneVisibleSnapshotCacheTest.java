package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RedstoneVisibleSnapshotCacheTest {
    private static RedstoneBlockObservation source(BlockPos position) {
        return new RedstoneBlockObservation("minecraft:overworld", position,
                "minecraft:redstone_block", Set.of(RedstoneRole.SIGNAL_SOURCE), Map.of(),
                RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE);
    }

    @Test
    void unchangedSnapshotIsReusedAndStateChangesInvalidateIt() {
        BlockPos target = new BlockPos(3, 64, 4);
        var observations = new LinkedHashMap<BlockPos, RedstoneBlockObservation>();
        var states = new LinkedHashMap<BlockPos, RedstoneOverlayState>();
        observations.put(target, source(target));
        states.put(target, RedstoneOverlayState.SOURCE_ACTIVE);
        var cache = new RedstoneVisibleSnapshotCache();
        var origin = new BlockPos(0, 64, 0);
        var filter = RedstoneScanFilter.all();

        var first = cache.snapshot(observations, states, origin, 8, 8, filter, 1);
        assertEquals(1, first.size());
        assertSame(first, cache.snapshot(observations, states, origin, 8, 8, filter, 1));

        states.remove(target);
        var hidden = cache.snapshot(observations, states, origin, 8, 8, filter, 2);
        assertTrue(hidden.isEmpty());
        assertNotSame(first, hidden);

        states.put(target, RedstoneOverlayState.SOURCE_ACTIVE);
        assertEquals(1, cache.snapshot(observations, states, origin, 8, 8, filter, 3).size());
        assertThrows(UnsupportedOperationException.class,
                () -> first.clear());
    }

    @Test
    void movementBoundsAndFilterInvalidateWithoutWorldStateChange() {
        BlockPos target = new BlockPos(3, 64, 4);
        var observations = Map.of(target, source(target));
        var states = Map.of(target, RedstoneOverlayState.SOURCE_ACTIVE);
        var cache = new RedstoneVisibleSnapshotCache();
        var filter = RedstoneScanFilter.all();

        assertEquals(1, cache.snapshot(observations, states,
                new BlockPos(0, 64, 0), 8, 8, filter, 1).size());
        assertTrue(cache.snapshot(observations, states,
                new BlockPos(20, 64, 0), 8, 8, filter, 1).isEmpty());
        assertTrue(cache.snapshot(observations, states,
                new BlockPos(0, 64, 0), 4, 8, filter, 1).isEmpty());

        var excluded = new RedstoneScanFilter(Set.of(), Set.of(),
                Set.of("minecraft:redstone_block"));
        assertTrue(cache.snapshot(observations, states,
                new BlockPos(0, 64, 0), 8, 8, excluded, 1).isEmpty());
        assertEquals(1, cache.snapshot(observations, states,
                new BlockPos(0, 64, 0), 8, 8, filter, 1).size());

        cache.clear();
        assertEquals(1, cache.snapshot(observations, states,
                new BlockPos(0, 64, 0), 8, 8, filter, 1).size());
    }
}
//#endif
