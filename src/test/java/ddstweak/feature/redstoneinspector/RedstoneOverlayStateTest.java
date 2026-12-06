package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RedstoneOverlayStateTest {
    private static RedstoneBlockObservation observation(String id, Map<String, String> properties) {
        return new RedstoneBlockObservation("minecraft:overworld", new BlockPos(1, 2, 3),
                id, Set.of(RedstoneRole.SIGNAL_RECEIVER), properties,
                RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE);
    }

    @Test
    void activeComponentsAreRedAndInactiveComponentsAreHidden() {
        assertEquals(RedstoneOverlayState.ACTIVE, RedstoneOverlayState.of(
                observation("minecraft:redstone_wire", Map.of("power", "8")), false));
        assertEquals(RedstoneOverlayState.ACTIVE, RedstoneOverlayState.of(
                observation("minecraft:dispenser", Map.of("triggered", "true")), true));
        assertEquals(RedstoneOverlayState.HIDDEN, RedstoneOverlayState.of(
                observation("minecraft:copper_bulb", Map.of("lit", "false")), true));
        assertEquals(RedstoneOverlayState.HIDDEN, RedstoneOverlayState.of(
                observation("minecraft:piston", Map.of("extended", "false")), false));
    }

    @Test
    void dualRoleSourcesFollowReceiverPriorityAndStayRed() {
        RedstoneBlockObservation repeater = new RedstoneBlockObservation("minecraft:overworld",
                new BlockPos(1, 2, 3), "minecraft:repeater",
                Set.of(RedstoneRole.SIGNAL_SOURCE, RedstoneRole.SIGNAL_RECEIVER),
                Map.of("powered", "true"),
                RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE);
        assertEquals(RedstoneOverlayState.ACTIVE, RedstoneOverlayState.of(repeater, false));
    }

    @Test
    void hopperLockStateHasItsOwnGreenAndRedSemantics() {
        assertEquals(RedstoneOverlayState.LOCKED, RedstoneOverlayState.of(
                observation("minecraft:hopper", Map.of("enabled", "false")), false));
        assertEquals(RedstoneOverlayState.HOPPER_UNLOCKED, RedstoneOverlayState.of(
                observation("minecraft:hopper", Map.of("enabled", "true")), false));
    }

    @Test
    void lockedRepeatersRemainRedAndActiveSourcesArePink() {
        assertEquals(RedstoneOverlayState.LOCKED, RedstoneOverlayState.of(
                observation("minecraft:repeater", Map.of("locked", "true")), false));
        RedstoneBlockObservation source = new RedstoneBlockObservation("minecraft:overworld",
                new BlockPos(1, 2, 3), "minecraft:redstone_block",
                Set.of(RedstoneRole.SIGNAL_SOURCE), Map.of(),
                RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE);
        assertEquals(RedstoneOverlayState.SOURCE_ACTIVE, RedstoneOverlayState.of(source, false));
    }

    @Test
    void poweredAndActivatorRailsAreShownOnlyWhenPowered() {
        for (String blockId : Set.of("minecraft:powered_rail", "minecraft:activator_rail")) {
            RedstoneBlockObservation powered = new RedstoneBlockObservation("minecraft:overworld",
                    new BlockPos(1, 2, 3), blockId, RedstoneBlockCatalog.classify(blockId),
                    Map.of("powered", "true"),
                    RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE);
            RedstoneBlockObservation unpowered = new RedstoneBlockObservation("minecraft:overworld",
                    new BlockPos(1, 2, 3), blockId, RedstoneBlockCatalog.classify(blockId),
                    Map.of("powered", "false"),
                    RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE);

            assertEquals(RedstoneOverlayState.ACTIVE, RedstoneOverlayState.of(powered, false));
            assertEquals(RedstoneOverlayState.HIDDEN, RedstoneOverlayState.of(unpowered, false));
        }
    }

    @Test
    void onlyInactiveQuasiConnectivityBlocksCanBeOrangeCandidates() {
        assertEquals(RedstoneOverlayState.BUD_CANDIDATE, RedstoneOverlayState.of(
                observation("minecraft:piston", Map.of("extended", "false")), true));
        assertEquals(RedstoneOverlayState.BUD_CANDIDATE, RedstoneOverlayState.of(
                observation("minecraft:dropper", Map.of("triggered", "false")), true));
        assertEquals(RedstoneOverlayState.ACTIVE, RedstoneOverlayState.of(
                observation("minecraft:sticky_piston", Map.of("extended", "true")), true));
        assertEquals(RedstoneOverlayState.HIDDEN, RedstoneOverlayState.of(
                observation("minecraft:crafter", Map.of("triggered", "false")), true));
    }
}
//#endif
