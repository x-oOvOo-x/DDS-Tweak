package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RedstoneBlockCatalogTest {
    @Test
    void classifiesSourcesReceiversAndActuatorsWithOverlappingRoles() {
        assertEquals(Set.of(RedstoneRole.SIGNAL_SOURCE, RedstoneRole.SIGNAL_RECEIVER),
                RedstoneBlockCatalog.classify("minecraft:redstone_wire"));
        assertEquals(Set.of(RedstoneRole.SIGNAL_SOURCE),
                RedstoneBlockCatalog.classify("minecraft:oak_button"));
        assertEquals(Set.of(RedstoneRole.SIGNAL_RECEIVER, RedstoneRole.ACTUATOR),
                RedstoneBlockCatalog.classify("minecraft:sticky_piston"));
        assertEquals(Set.of(RedstoneRole.SIGNAL_RECEIVER),
                RedstoneBlockCatalog.classify("minecraft:redstone_lamp"));
        assertEquals(Set.of(RedstoneRole.SIGNAL_SOURCE),
                RedstoneBlockCatalog.classify("minecraft:redstone_block"));
        assertEquals(Set.of(RedstoneRole.SIGNAL_SOURCE),
                RedstoneBlockCatalog.classify("minecraft:lever"));
        assertEquals(Set.of(RedstoneRole.SIGNAL_SOURCE),
                RedstoneBlockCatalog.classify("minecraft:stone_button"));
        assertEquals(Set.of(RedstoneRole.SIGNAL_SOURCE, RedstoneRole.SIGNAL_RECEIVER),
                RedstoneBlockCatalog.classify("minecraft:repeater"));
        assertEquals(Set.of(RedstoneRole.SIGNAL_RECEIVER, RedstoneRole.ACTUATOR),
                RedstoneBlockCatalog.classify("minecraft:powered_rail"));
        assertEquals(Set.of(RedstoneRole.SIGNAL_RECEIVER, RedstoneRole.ACTUATOR),
                RedstoneBlockCatalog.classify("minecraft:activator_rail"));
        assertEquals(Set.of(RedstoneRole.SIGNAL_SOURCE),
                RedstoneBlockCatalog.classify("minecraft:detector_rail"));
    }

    @Test
    void supportsWoodFamiliesAndNamespacedIdsWithoutGuessingUnknownBlocks() {
        assertTrue(RedstoneBlockCatalog.isKnownRedstoneBlock("minecraft:cherry_pressure_plate"));
        assertTrue(RedstoneBlockCatalog.isKnownRedstoneBlock("minecraft:crimson_fence_gate"));
        assertFalse(RedstoneBlockCatalog.isKnownRedstoneBlock("modid:unknown_machine"));
        assertFalse(RedstoneBlockCatalog.isKnownRedstoneBlock("modid:oak_button"));
        assertFalse(RedstoneBlockCatalog.isKnownRedstoneBlock("oak_button"));
        assertFalse(RedstoneBlockCatalog.isKnownRedstoneBlock("minecraft:stone"));
        assertTrue(RedstoneBlockCatalog.classify(null).isEmpty());
        assertTrue(RedstoneBlockCatalog.classify("").isEmpty());
    }

    @Test
    void returnsImmutableRoleSets() {
        Set<RedstoneRole> roles = RedstoneBlockCatalog.classify("minecraft:lever");
        assertThrows(UnsupportedOperationException.class, () -> roles.add(RedstoneRole.ACTUATOR));
    }
}
//#endif
