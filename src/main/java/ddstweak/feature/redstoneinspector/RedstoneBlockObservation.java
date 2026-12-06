package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.core.BlockPos;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Immutable client-visible block-state observation; not a server tick/update queue. */
public record RedstoneBlockObservation(
        String dimension,
        BlockPos position,
        String blockId,
        Set<RedstoneRole> roles,
        Map<String, String> properties,
        Evidence evidence
) {
    public enum Evidence {
        CLIENT_SYNCHRONIZED_BLOCK_STATE
    }

    public RedstoneBlockObservation {
        if (dimension == null || dimension.isBlank()) throw new IllegalArgumentException("Dimension is required");
        Objects.requireNonNull(position, "position");
        if (blockId == null || blockId.isBlank()) throw new IllegalArgumentException("Block id is required");
        Objects.requireNonNull(roles, "roles");
        Objects.requireNonNull(properties, "properties");
        Objects.requireNonNull(evidence, "evidence");
        position = position.immutable();
        roles = roles.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(roles));
        properties = Collections.unmodifiableMap(new LinkedHashMap<>(properties));
    }

    public boolean hasRole(RedstoneRole role) {
        return roles.contains(role);
    }

    /** Redstone level when the block exposes a numeric power property. */
    public Integer signalStrength() {
        String value = properties.get("power");
        if (value == null) return null;
        try {
            int strength = Integer.parseInt(value);
            return strength >= 0 && strength <= 15 ? strength : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** Explicit boolean property, if the block exposes one. */
    public Boolean booleanProperty(String name) {
        String value = properties.get(name);
        return "true".equals(value) ? Boolean.TRUE : "false".equals(value) ? Boolean.FALSE : null;
    }
}
//#endif
