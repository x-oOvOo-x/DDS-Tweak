package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RedstoneBlockObservationTest {
    @Test
    void snapshotsDefensivelyCopyPositionRolesAndProperties() {
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos(1, 2, 3);
        EnumSet<RedstoneRole> roles = EnumSet.of(RedstoneRole.SIGNAL_RECEIVER);
        var properties = new java.util.LinkedHashMap<>(Map.of("powered", "true", "power", "12"));
        var observation = new RedstoneBlockObservation("minecraft:overworld", mutable,
                "minecraft:redstone_wire", roles, properties,
                RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE);

        mutable.set(9, 9, 9);
        roles.clear();
        properties.put("power", "0");

        assertEquals(new BlockPos(1, 2, 3), observation.position());
        assertTrue(observation.hasRole(RedstoneRole.SIGNAL_RECEIVER));
        assertEquals(12, observation.signalStrength());
        assertEquals(Boolean.TRUE, observation.booleanProperty("powered"));
        assertThrows(UnsupportedOperationException.class,
                () -> observation.properties().put("powered", "false"));
    }

    @Test
    void malformedOrNonRedstonePropertiesRemainUnknown() {
        var observation = new RedstoneBlockObservation("minecraft:overworld", new BlockPos(0, 0, 0),
                "minecraft:lever", Set.of(RedstoneRole.SIGNAL_SOURCE), Map.of("power", "16", "powered", "maybe"),
                RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE);
        assertNull(observation.signalStrength());
        assertNull(observation.booleanProperty("powered"));
        assertNull(observation.booleanProperty("missing"));
    }

    @Test
    void rejectsInvalidIdentityAndEvidence() {
        assertThrows(IllegalArgumentException.class, () -> new RedstoneBlockObservation(
                "", new BlockPos(0, 0, 0), "minecraft:lever", Set.of(RedstoneRole.SIGNAL_SOURCE),
                Map.of(), RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE));
        assertThrows(IllegalArgumentException.class, () -> new RedstoneBlockObservation(
                "minecraft:overworld", new BlockPos(0, 0, 0), "", Set.of(), Map.of(),
                RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE));
    }
}
//#endif
