package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RedstoneQuasiConnectivityDetectorTest {
    private static RedstoneBlockObservation observation(String id, Map<String, String> properties) {
        return new RedstoneBlockObservation("minecraft:overworld", new BlockPos(4, 8, 4),
                id, Set.of(RedstoneRole.ACTUATOR), properties,
                RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE);
    }

    private static Set<BlockPos> loadedQcNeighborhood(BlockPos target) {
        BlockPos upper = target.above();
        Set<BlockPos> loaded = new HashSet<>();
        loaded.add(target);
        loaded.add(upper);
        for (Direction direction : Direction.values()) {
            loaded.add(upper.relative(direction));
            loaded.add(target.relative(direction));
        }
        return loaded;
    }

    @Test
    void detectsPoweredUpperActivationSpaceForInactiveQcBlocks() {
        BlockPos target = new BlockPos(4, 8, 4);
        BlockPos upper = target.above();
        Set<BlockPos> loaded = loadedQcNeighborhood(target);
        Set<BlockPos> powered = Set.of(upper);

        assertTrue(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:piston", Map.of("extended", "false")), loaded::contains, powered::contains));
        assertTrue(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:sticky_piston", Map.of("extended", "false")), loaded::contains, powered::contains));
        assertTrue(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:dispenser", Map.of("triggered", "false")), loaded::contains, powered::contains));
        assertTrue(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:dropper", Map.of("triggered", "false")), loaded::contains, powered::contains));
    }

    @Test
    void incompleteNeighborhoodOrMissingPowerDoesNotCreateCandidate() {
        BlockPos target = new BlockPos(4, 8, 4);
        BlockPos upper = target.above();
        Set<BlockPos> loaded = loadedQcNeighborhood(target);
        assertFalse(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:piston", Map.of("extended", "false")), loaded::contains, ignored -> false));

        loaded.remove(upper.relative(Direction.NORTH));
        assertFalse(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:piston", Map.of("extended", "false")), loaded::contains, ignored -> true));
    }

    @Test
    void directlyPoweredInactiveBlockIsNotMisidentifiedAsQcSpecific() {
        BlockPos target = new BlockPos(4, 8, 4);
        BlockPos upper = target.above();
        Set<BlockPos> loaded = loadedQcNeighborhood(target);
        Set<BlockPos> powered = Set.of(target, upper);

        assertFalse(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:piston", Map.of("extended", "false")),
                loaded::contains, powered::contains));
        assertFalse(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:dropper", Map.of("triggered", "false")),
                loaded::contains, powered::contains));
    }

    @Test
    void unknownDirectPowerNeighborhoodRemainsUnclassified() {
        BlockPos target = new BlockPos(4, 8, 4);
        BlockPos upper = target.above();
        Set<BlockPos> loaded = loadedQcNeighborhood(target);
        loaded.remove(target.relative(Direction.SOUTH));

        assertFalse(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:sticky_piston", Map.of("extended", "false")),
                loaded::contains, upper::equals));
    }

    @Test
    void activeAndNonQcBlocksAreNotCandidates() {
        BlockPos target = new BlockPos(4, 8, 4);
        Set<BlockPos> loaded = loadedQcNeighborhood(target);
        assertFalse(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:piston", Map.of("extended", "true")), loaded::contains, ignored -> true));
        assertFalse(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:hopper", Map.of("enabled", "true")), loaded::contains, ignored -> true));
        assertFalse(RedstoneQuasiConnectivityDetector.isCandidate(
                observation("minecraft:copper_bulb", Map.of("lit", "false")), loaded::contains, ignored -> true));
    }
}
//#endif
