package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RedstoneScanFilterTest {
    @Test
    void allAcceptsOnlyCataloguedBlocks() {
        RedstoneScanFilter filter = RedstoneScanFilter.all();
        assertTrue(filter.matches("minecraft:lever", RedstoneBlockCatalog.classify("minecraft:lever")));
        assertFalse(filter.matches("minecraft:stone", Set.of()));
        assertFalse(filter.matches(null, Set.of(RedstoneRole.SIGNAL_SOURCE)));
    }

    @Test
    void rolesAreUnionAndBlockIdExclusionsTakePriority() {
        var filter = new RedstoneScanFilter(
                Set.of(RedstoneRole.SIGNAL_SOURCE, RedstoneRole.ACTUATOR),
                Set.of("minecraft:lever", "minecraft:piston", "minecraft:redstone_lamp"),
                Set.of("minecraft:piston"));
        assertTrue(filter.matches("minecraft:lever", RedstoneBlockCatalog.classify("minecraft:lever")));
        assertFalse(filter.matches("minecraft:piston", RedstoneBlockCatalog.classify("minecraft:piston")));
        assertFalse(filter.matches("minecraft:redstone_lamp", RedstoneBlockCatalog.classify("minecraft:redstone_lamp")));
        assertFalse(filter.matches("minecraft:observer", RedstoneBlockCatalog.classify("minecraft:observer")));
    }

    @Test
    void snapshotsMutableInputAndRejectsUnqualifiedIds() {
        var roles = new HashSet<>(Set.of(RedstoneRole.ACTUATOR));
        var included = new HashSet<>(Set.of("minecraft:dropper"));
        var filter = new RedstoneScanFilter(roles, included, Set.of());
        roles.clear();
        included.clear();
        assertTrue(filter.matches("minecraft:dropper", RedstoneBlockCatalog.classify("minecraft:dropper")));
        assertThrows(UnsupportedOperationException.class, () -> filter.roles().add(RedstoneRole.SIGNAL_SOURCE));
        assertThrows(IllegalArgumentException.class,
                () -> new RedstoneScanFilter(Set.of(), Set.of("dropper"), Set.of()));
    }

    @Test
    void excludingRedstoneTorchItemAlsoExcludesWallMountedVariant() {
        RedstoneScanFilter filter = new RedstoneScanFilter(Set.of(), Set.of(),
                Set.of("minecraft:redstone_torch"));

        assertFalse(filter.matches("minecraft:redstone_torch",
                RedstoneBlockCatalog.classify("minecraft:redstone_torch")));
        assertFalse(filter.matches("minecraft:redstone_wall_torch",
                RedstoneBlockCatalog.classify("minecraft:redstone_wall_torch")));
        assertTrue(filter.matches("minecraft:redstone_block",
                RedstoneBlockCatalog.classify("minecraft:redstone_block")));
    }

    @Test
    void includingRedstoneTorchItemAlsoIncludesWallMountedVariant() {
        RedstoneScanFilter filter = new RedstoneScanFilter(Set.of(),
                Set.of("minecraft:redstone_torch"), Set.of());

        assertTrue(filter.matches("minecraft:redstone_torch",
                RedstoneBlockCatalog.classify("minecraft:redstone_torch")));
        assertTrue(filter.matches("minecraft:redstone_wall_torch",
                RedstoneBlockCatalog.classify("minecraft:redstone_wall_torch")));
        assertFalse(filter.matches("minecraft:redstone_block",
                RedstoneBlockCatalog.classify("minecraft:redstone_block")));
    }

    @Test
    void explicitlySelectingItemlessWallVariantRemainsSpecific() {
        RedstoneScanFilter exclude = new RedstoneScanFilter(Set.of(), Set.of(),
                Set.of("minecraft:redstone_wall_torch"));
        RedstoneScanFilter include = new RedstoneScanFilter(Set.of(),
                Set.of("minecraft:redstone_wall_torch"), Set.of());

        assertFalse(exclude.matches("minecraft:redstone_wall_torch",
                RedstoneBlockCatalog.classify("minecraft:redstone_wall_torch")));
        assertTrue(exclude.matches("minecraft:redstone_torch",
                RedstoneBlockCatalog.classify("minecraft:redstone_torch")));
        assertTrue(include.matches("minecraft:redstone_wall_torch",
                RedstoneBlockCatalog.classify("minecraft:redstone_wall_torch")));
        assertFalse(include.matches("minecraft:redstone_torch",
                RedstoneBlockCatalog.classify("minecraft:redstone_torch")));
    }

}
//#endif
