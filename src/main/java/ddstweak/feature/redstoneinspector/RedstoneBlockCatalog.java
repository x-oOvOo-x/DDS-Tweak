package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.Locale;

/**
 * Conservative vanilla block-role catalog.
 * Classification describes known interaction roles, not current power,
 * causal signal direction, or pending neighbor updates. Unknown/modded blocks
 * are intentionally left unclassified until explicitly added.
 */
public final class RedstoneBlockCatalog {
    private static final Set<String> SOURCES = Set.of(
            "redstone_block", "redstone_torch", "redstone_wall_torch", "redstone_wire", "repeater", "comparator", "lever",
            "daylight_detector", "detector_rail", "tripwire", "tripwire_hook",
            "observer", "sculk_sensor", "calibrated_sculk_sensor", "lightning_rod", "target"
    );
    private static final Set<String> RECEIVERS = Set.of(
            "redstone_wire", "repeater", "comparator", "redstone_lamp",
            "piston", "sticky_piston", "dispenser", "dropper", "hopper",
            "note_block", "crafter", "tnt", "copper_bulb", "exposed_copper_bulb",
            "weathered_copper_bulb", "oxidized_copper_bulb",
            "waxed_copper_bulb", "waxed_exposed_copper_bulb",
            "waxed_weathered_copper_bulb", "waxed_oxidized_copper_bulb",
            "observer", "sculk_sensor", "calibrated_sculk_sensor",
            "iron_door", "iron_trapdoor", "powered_rail", "activator_rail"
    );
    private static final Set<String> QUASI_CONNECTIVITY = Set.of(
            "piston", "sticky_piston", "dispenser", "dropper"
    );
    private static final Set<String> ACTUATORS = Set.of(
            "piston", "sticky_piston", "dispenser", "dropper", "hopper",
            "note_block", "crafter", "tnt",
            "copper_bulb", "exposed_copper_bulb", "weathered_copper_bulb", "oxidized_copper_bulb",
            "waxed_copper_bulb", "waxed_exposed_copper_bulb",
            "waxed_weathered_copper_bulb", "waxed_oxidized_copper_bulb",
            "iron_door", "iron_trapdoor", "powered_rail", "activator_rail"
    );

    private RedstoneBlockCatalog() {}

    public static Set<RedstoneRole> classify(String blockId) {
        if (blockId == null || blockId.isBlank()) return Set.of();
        int separator = blockId.indexOf(':');
        if (separator < 0 || !"minecraft".equals(blockId.substring(0, separator))) return Set.of();
        String path = blockId.substring(separator + 1).toLowerCase(Locale.ROOT);
        EnumSet<RedstoneRole> roles = EnumSet.noneOf(RedstoneRole.class);

        if (SOURCES.contains(path) || isButton(path) || isPressurePlate(path)) {
            roles.add(RedstoneRole.SIGNAL_SOURCE);
        }
        if (RECEIVERS.contains(path) || isDoorOrGate(path)) {
            roles.add(RedstoneRole.SIGNAL_RECEIVER);
        }
        if (ACTUATORS.contains(path) || isDoorOrGate(path)) {
            roles.add(RedstoneRole.ACTUATOR);
        }
        return roles.isEmpty() ? Set.of() : Collections.unmodifiableSet(roles);
    }

    public static boolean isKnownRedstoneBlock(String blockId) {
        return !classify(blockId).isEmpty();
    }

    public static boolean isQuasiConnectivityBlock(String blockId) {
        if (blockId == null) return false;
        int separator = blockId.indexOf(':');
        return separator > 0 && "minecraft".equals(blockId.substring(0, separator))
                && QUASI_CONNECTIVITY.contains(blockId.substring(separator + 1).toLowerCase(Locale.ROOT));
    }

    private static boolean isButton(String path) {
        return path.endsWith("_button");
    }

    private static boolean isPressurePlate(String path) {
        return path.endsWith("_pressure_plate");
    }

    private static boolean isDoorOrGate(String path) {
        return path.endsWith("_door") || path.endsWith("_trapdoor") || path.endsWith("_fence_gate");
    }
}
//#endif
