package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RedstoneObservedStatusTest {
    private static RedstoneBlockObservation observation(String id, Map<String, String> properties) {
        return new RedstoneBlockObservation("minecraft:overworld", new BlockPos(1, 2, 3),
                id, Set.of(RedstoneRole.SIGNAL_RECEIVER), properties,
                RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE);
    }

    @Test
    void signalStrengthOnlyUsesExplicitValidBlockProperty() {
        assertEquals(RedstoneObservedStatus.SIGNAL_PRESENT,
                RedstoneObservedStatus.of(observation("minecraft:redstone_wire", Map.of("power", "9"))));
        assertEquals(RedstoneObservedStatus.SIGNAL_ABSENT,
                RedstoneObservedStatus.of(observation("minecraft:redstone_wire", Map.of("power", "0"))));
        assertEquals(RedstoneObservedStatus.UNKNOWN,
                RedstoneObservedStatus.of(observation("minecraft:redstone_wire", Map.of("power", "18"))));
    }

    @Test
    void observedActuatorPropertiesAreNotMistakenForServerScheduledUpdates() {
        assertEquals(RedstoneObservedStatus.TRIGGERED,
                RedstoneObservedStatus.of(observation("minecraft:dispenser", Map.of("triggered", "true"))));
        assertEquals(RedstoneObservedStatus.NOT_TRIGGERED,
                RedstoneObservedStatus.of(observation("minecraft:dropper", Map.of("triggered", "false"))));
        assertEquals(RedstoneObservedStatus.EXTENDED,
                RedstoneObservedStatus.of(observation("minecraft:piston", Map.of("extended", "true"))));
        assertEquals(RedstoneObservedStatus.RETRACTED,
                RedstoneObservedStatus.of(observation("minecraft:piston", Map.of("extended", "false"))));
        assertEquals(RedstoneObservedStatus.LIT,
                RedstoneObservedStatus.of(observation("minecraft:copper_bulb", Map.of("lit", "true"))));
    }

    @Test
    void hopperEnabledMeansUnlockedAndRepeaterLockWins() {
        assertEquals(RedstoneObservedStatus.LOCKED,
                RedstoneObservedStatus.of(observation("minecraft:hopper", Map.of("enabled", "false"))));
        assertEquals(RedstoneObservedStatus.UNLOCKED,
                RedstoneObservedStatus.of(observation("minecraft:hopper", Map.of("enabled", "true"))));
        assertEquals(RedstoneObservedStatus.LOCKED,
                RedstoneObservedStatus.of(observation("minecraft:repeater", Map.of("locked", "true", "powered", "true"))));
    }

    @Test
    void redstoneBlockIsAnAlwaysActiveSource() {
        assertEquals(RedstoneObservedStatus.SIGNAL_PRESENT,
                RedstoneObservedStatus.of(observation("minecraft:redstone_block", Map.of())));
    }

    @Test
    void unknownDoesNotAssumeNoSignal() {
        assertEquals(RedstoneObservedStatus.UNKNOWN,
                RedstoneObservedStatus.of(observation("minecraft:lever", Map.of())));
        assertEquals(RedstoneObservedStatus.UNKNOWN,
                RedstoneObservedStatus.of(observation("minecraft:oak_door", Map.of("open", "true"))));
        assertTrue(RedstoneObservedStatus.SIGNAL_PRESENT.isActive());
        assertTrue(RedstoneObservedStatus.LOCKED.isActive());
        assertFalse(RedstoneObservedStatus.UNLOCKED.isActive());
        assertFalse(RedstoneObservedStatus.UNKNOWN.isActive());
    }

    @Test
    void optionsSelectOneRoleOrAll() {
        assertTrue(RedstoneScanViewMode.ALL.roles().isEmpty());
        assertEquals(Set.of(RedstoneRole.ACTUATOR), RedstoneScanViewMode.ACTUATORS.roles());
        assertEquals(RedstoneScanViewMode.SOURCES, RedstoneScanViewMode.ALL.fromString("sources"));
        assertEquals(RedstoneScanViewMode.ALL, RedstoneScanViewMode.ALL.fromString("invalid"));
    }
}
//#endif
