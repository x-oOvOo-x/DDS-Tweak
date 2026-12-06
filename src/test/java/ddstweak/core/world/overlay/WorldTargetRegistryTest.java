package ddstweak.core.world.overlay;

//#if MC >= 12111
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorldTargetRegistryTest {
    @Test
    void targetPositionsAreImmutableAndSortedByPriorityThenId() {
        WorldTargetRegistry registry = new WorldTargetRegistry();
        Object world = new Object();
        registry.enterWorld(world, "minecraft:overworld");
        BlockPos.MutableBlockPos source = new BlockPos.MutableBlockPos(1, 2, 3);
        assertTrue(registry.put(new WorldTargetRegistry.Target("b", "minecraft:overworld", source, "B", 5)));
        assertTrue(registry.put(new WorldTargetRegistry.Target("a", "minecraft:overworld", new BlockPos(4, 5, 6), "A", 5)));
        assertTrue(registry.put(new WorldTargetRegistry.Target("top", "minecraft:overworld", new BlockPos(7, 8, 9), "Top", 10)));
        source.set(9, 9, 9);
        assertEquals(new BlockPos(1, 2, 3), registry.get("b").pos());
        assertEquals(List.of("top", "a", "b"),
                registry.snapshot().stream().map(WorldTargetRegistry.Target::id).toList());
        assertNotNull(registry.get("b"));
    }

    @Test
    void rejectsWrongDimensionAndClearsOnWorldOrDimensionChange() {
        WorldTargetRegistry registry = new WorldTargetRegistry();
        Object world = new Object();
        registry.enterWorld(world, "minecraft:overworld");
        assertFalse(registry.put(new WorldTargetRegistry.Target("nether", "minecraft:the_nether",
                new BlockPos(0, 0, 0), "Nether", 0)));
        assertTrue(registry.put(new WorldTargetRegistry.Target("one", "minecraft:overworld",
                new BlockPos(0, 0, 0), "One", 0)));

        registry.enterWorld(world, "minecraft:the_nether");
        assertEquals(0, registry.size());
        assertTrue(registry.put(new WorldTargetRegistry.Target("two", "minecraft:the_nether",
                new BlockPos(1, 0, 0), "Two", 0)));

        registry.enterWorld(new Object(), "minecraft:the_nether");
        assertEquals(0, registry.size());
        registry.clear();
        assertEquals(0, registry.size());
    }

    @Test
    void enforcesBoundedTargetsAndReplacement() {
        WorldTargetRegistry registry = new WorldTargetRegistry();
        registry.enterWorld(new Object(), "minecraft:overworld");
        for (int i = 0; i < WorldTargetRegistry.MAX_TARGETS; i++) {
            assertTrue(registry.put(new WorldTargetRegistry.Target("id-" + i, "minecraft:overworld",
                    new BlockPos(i, 0, 0), "Target " + i, i)));
        }
        assertTrue(registry.put(new WorldTargetRegistry.Target("id-0", "minecraft:overworld",
                new BlockPos(0, 1, 0), "Updated", 999)));
        assertEquals(WorldTargetRegistry.MAX_TARGETS, registry.size());
        assertThrows(IllegalStateException.class, () -> registry.put(
                new WorldTargetRegistry.Target("overflow", "minecraft:overworld",
                        new BlockPos(0, 0, 0), "Overflow", 0)));
        assertEquals("Updated", registry.snapshot().get(0).label());
        assertTrue(registry.remove("id-0"));
        assertFalse(registry.remove("missing"));
    }
}
//#endif
