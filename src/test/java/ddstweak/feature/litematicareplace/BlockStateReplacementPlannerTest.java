package ddstweak.feature.litematicareplace;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class BlockStateReplacementPlannerTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void ordinaryPairsUseNativeWhileMultiStatePairsRequireEnhancement() {
        assertFalse(BlockStateReplacementPlanner.needsEnhancedTask(
                BlockStateReplacementPlanner.plan(Blocks.STONE, Blocks.COBBLESTONE)));
        assertTrue(BlockStateReplacementPlanner.needsEnhancedTask(
                BlockStateReplacementPlanner.plan(Blocks.OAK_LOG, Blocks.BIRCH_LOG)));
        assertTrue(BlockStateReplacementPlanner.needsEnhancedTask(
                BlockStateReplacementPlanner.plan(Blocks.STONE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_STAIRS)));
        assertThrows(IllegalArgumentException.class,
                () -> BlockStateReplacementPlanner.needsEnhancedTask(java.util.List.of()));
    }

    @Test
    void selectsOnlyObservedExactSourceStatesWithoutDuplicates() {
        var plan = BlockStateReplacementPlanner.plan(Blocks.OAK_STAIRS, Blocks.BIRCH_STAIRS);
        var states = java.util.List.of(plan.get(4).source(), plan.get(37).source(), plan.get(4).source(),
                Blocks.STONE.defaultBlockState(), plan.get(79).target(), plan.get(79).source());
        var observation = new BlockStateReplacementPlanner.Observation(plan);
        assertTrue(observation.scanSection(0, 0, 0, states.size() - 1, 0, 0,
                p -> states.stream().anyMatch(p), (x, y, z) -> states.get(x), () -> true));
        assertEquals(java.util.List.of(plan.get(4), plan.get(37), plan.get(79)), observation.result());
    }

    @Test
    void absentPaletteSkipsAllReadsEvenWithNoRemainingBlockBudget() {
        var plan = BlockStateReplacementPlanner.plan(Blocks.OAK_STAIRS, Blocks.BIRCH_STAIRS);
        var observation = new BlockStateReplacementPlanner.Observation(plan);
        assertTrue(observation.scanSection(0, 0, 0, 15, 15, 15,
                p -> p.test(Blocks.STONE.defaultBlockState()),
                (x, y, z) -> { throw new AssertionError("irrelevant section must not be scanned"); }, () -> false));
        assertTrue(observation.result().isEmpty());
        assertEquals(1, observation.skippedSections());
    }

    @Test
    void palettePresenceDoesNotCountAsActualPresenceOutsideSelectionOrFromUnusedEntry() {
        var plan = BlockStateReplacementPlanner.plan(Blocks.OAK_STAIRS, Blocks.BIRCH_STAIRS);
        var observation = new BlockStateReplacementPlanner.Observation(plan);
        var count = new java.util.concurrent.atomic.AtomicInteger();
        assertTrue(observation.scanSection(3, 4, 5, 4, 5, 6,
                p -> p.test(plan.get(79).source()), (x, y, z) -> {
                    assertTrue(x >= 3 && x <= 4 && y >= 4 && y <= 5 && z >= 5 && z <= 6);
                    count.incrementAndGet();
                    return Blocks.STONE.defaultBlockState();
                }, () -> true));
        assertEquals(8, count.get());
        assertTrue(observation.result().isEmpty());
        assertEquals(0, observation.skippedSections());
    }

    @Test
    void alreadyObservedStatesCanSkipLaterSections() {
        var plan = BlockStateReplacementPlanner.plan(Blocks.OAK_STAIRS, Blocks.BIRCH_STAIRS);
        var observation = new BlockStateReplacementPlanner.Observation(plan);
        var state = plan.get(4).source();
        assertTrue(observation.scanSection(0, 0, 0, 0, 0, 0,
                p -> p.test(state), (x, y, z) -> state, () -> true));
        assertTrue(observation.scanSection(0, 0, 0, 15, 15, 15,
                p -> p.test(state),
                (x, y, z) -> { throw new AssertionError("already observed state"); }, () -> false));
        assertEquals(java.util.List.of(plan.get(4)), observation.result());
    }

    @Test
    void partialObservationFallsBackToEntirePlan() {
        var plan = BlockStateReplacementPlanner.plan(Blocks.OAK_STAIRS, Blocks.BIRCH_STAIRS);
        var observation = new BlockStateReplacementPlanner.Observation(plan);
        var budget = new java.util.concurrent.atomic.AtomicInteger(2);
        assertFalse(observation.scanSection(0, 0, 0, 3, 0, 0,
                p -> true, (x, y, z) -> plan.get(x).source(), () -> budget.getAndDecrement() > 0));
        assertSame(plan, observation.result());
        assertFalse(observation.scanSection(0, 0, 0, 0, 0, 0,
                p -> true, (x, y, z) -> { throw new AssertionError("must not read"); }, () -> true));
        assertSame(plan, observation.result());
    }

    @Test
    void allObservedStatesKeepEntirePlanAndStopScanning() {
        var plan = BlockStateReplacementPlanner.plan(Blocks.OAK_STAIRS, Blocks.BIRCH_STAIRS);
        var observation = new BlockStateReplacementPlanner.Observation(plan);
        var count = new java.util.concurrent.atomic.AtomicInteger();
        assertTrue(observation.scanSection(0, 0, 0, 15, 0, 15,
                p -> true, (x, y, z) -> plan.get(count.getAndIncrement()).source(), () -> true));
        assertEquals(plan.size(), count.get());
        assertTrue(observation.allFound());
        assertSame(plan, observation.result());
    }

    @Test
    void preservesAllEightyStairStates() {
        var pairs = BlockStateReplacementPlanner.plan(Blocks.STONE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_STAIRS);
        assertEquals(80, pairs.size());
        assertEquals(80, pairs.stream().map(BlockStateReplacementPlanner.Replacement::source).distinct().count());
        assertEquals(80, pairs.stream().map(BlockStateReplacementPlanner.Replacement::target).distinct().count());
        for (var pair : pairs) {
            assertSame(Blocks.STONE_BRICK_STAIRS, pair.source().getBlock());
            assertSame(Blocks.DEEPSLATE_BRICK_STAIRS, pair.target().getBlock());
            assertEquals(pair.source().getValues(), pair.target().getValues());
        }
        assertThrows(UnsupportedOperationException.class, pairs::clear);
    }

    @Test
    void commandArgumentsPreserveEverySourcePropertyAndNeverUseAnUnfilteredFill() {
        var pairs = BlockStateReplacementPlanner.plan(Blocks.STONE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_STAIRS);
        var filters = new java.util.HashSet<String>();
        for (var pair : pairs) {
            String command = pair.fillArguments();
            String[] parts = command.split(" replace ", -1);
            assertEquals(2, parts.length);
            assertTrue(parts[0].startsWith("minecraft:deepslate_brick_stairs["));
            assertTrue(parts[1].startsWith("minecraft:stone_brick_stairs["));
            assertTrue(parts[1].endsWith("]"));
            assertEquals(parts[1] + " " + parts[0], pair.worldEditArguments());
            for (String property : new String[]{"facing=", "half=", "shape=", "waterlogged="}) {
                assertTrue(parts[0].contains(property), command);
                assertTrue(parts[1].contains(property), command);
            }
            assertTrue(filters.add(parts[1]), "Duplicate filter: " + parts[1]);
        }
        assertEquals(80, filters.size());
    }

    @Test
    void preservesLogAndSlabProperties() {
        var logs = BlockStateReplacementPlanner.plan(Blocks.OAK_LOG, Blocks.BIRCH_LOG);
        assertEquals(3, logs.size());
        for (var pair : logs) {
            assertEquals(pair.source().getValue(BlockStateProperties.AXIS),
                    pair.target().getValue(BlockStateProperties.AXIS));
        }

        var slabs = BlockStateReplacementPlanner.plan(Blocks.STONE_SLAB, Blocks.COBBLESTONE_SLAB);
        assertEquals(6, slabs.size());
        for (var pair : slabs) {
            assertEquals(pair.source().getValues(), pair.target().getValues());
        }
    }

    @Test
    void rejectsAnyMissingExtraOrIncompatiblePropertyBeforeExecution() {
        assertThrows(IllegalArgumentException.class,
                () -> BlockStateReplacementPlanner.plan(Blocks.OAK_DOOR, Blocks.STONE_BRICK_STAIRS));
        assertThrows(IllegalArgumentException.class,
                () -> BlockStateReplacementPlanner.plan(Blocks.STONE, Blocks.STONE_BRICK_STAIRS));
        assertThrows(IllegalArgumentException.class,
                () -> BlockStateReplacementPlanner.plan(Blocks.STONE_BRICK_STAIRS, Blocks.STONE));
        assertThrows(IllegalArgumentException.class,
                () -> BlockStateReplacementPlanner.plan(Blocks.OAK_LOG, Blocks.STONE_BRICK_STAIRS));
        assertThrows(IllegalArgumentException.class,
                () -> BlockStateReplacementPlanner.plan(Blocks.RAIL, Blocks.POWERED_RAIL));
    }

    @Test
    void airPairsUseNativeReplacementBeforeStateMapping() {
        for (var air : java.util.List.of(Blocks.AIR, Blocks.CAVE_AIR, Blocks.VOID_AIR)) {
            for (var other : java.util.List.of(Blocks.GRASS_BLOCK, Blocks.OAK_STAIRS, Blocks.CHEST, Blocks.AIR)) {
                assertTrue(BlockStateReplacementPlanner.usesNativeAirReplacement(
                        air.defaultBlockState(), other.defaultBlockState()));
                assertTrue(BlockStateReplacementPlanner.usesNativeAirReplacement(
                        other.defaultBlockState(), air.defaultBlockState()));
            }
        }
        assertFalse(BlockStateReplacementPlanner.usesNativeAirReplacement(
                Blocks.OAK_STAIRS.defaultBlockState(), Blocks.BIRCH_STAIRS.defaultBlockState()));
        assertFalse(BlockStateReplacementPlanner.usesNativeAirReplacement(
                Blocks.CHEST.defaultBlockState(), Blocks.STONE.defaultBlockState()));
    }

    @Test
    void rejectsBlockEntitiesAndSkipsSameBlock() {
        assertThrows(IllegalArgumentException.class,
                () -> BlockStateReplacementPlanner.plan(Blocks.CHEST, Blocks.STONE));
        assertThrows(IllegalArgumentException.class,
                () -> BlockStateReplacementPlanner.plan(Blocks.STONE, Blocks.CHEST));
        assertThrows(IllegalArgumentException.class,
                () -> BlockStateReplacementPlanner.plan(Blocks.AIR, Blocks.STONE));
        assertThrows(IllegalArgumentException.class,
                () -> BlockStateReplacementPlanner.plan(Blocks.STONE, Blocks.AIR));
        assertTrue(BlockStateReplacementPlanner.plan(Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_STAIRS).isEmpty());
    }
}
