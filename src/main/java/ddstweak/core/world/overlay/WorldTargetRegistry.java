package ddstweak.core.world.overlay;

//#if MC >= 12111
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Bounded, dimension-scoped target model shared by world inspection features.
 * Targets are client observations/bookmarks, not server-authoritative entities.
 */
public final class WorldTargetRegistry {
    public static final int MAX_TARGETS = 512;

    public record Target(String id, String dimension, BlockPos pos, String label, int priority) {
        public Target {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("Target id must not be blank");
            if (dimension == null || dimension.isBlank()) throw new IllegalArgumentException("Dimension must not be blank");
            Objects.requireNonNull(pos, "pos");
            if (label == null || label.isBlank()) throw new IllegalArgumentException("Target label must not be blank");
            pos = pos.immutable();
        }
    }

    private final Map<String, Target> targets = new LinkedHashMap<>();
    private Object worldIdentity;
    private String dimension;

    /** Call on the client thread when the active ClientLevel changes. */
    public void enterWorld(Object world, String dimensionId) {
        if (world == null) {
            clear();
            return;
        }
        if (dimensionId == null || dimensionId.isBlank()) {
            throw new IllegalArgumentException("Dimension id must not be blank");
        }
        if (worldIdentity != world || !dimensionId.equals(dimension)) {
            targets.clear();
            worldIdentity = world;
            dimension = dimensionId;
        }
    }

    public boolean put(Target target) {
        Objects.requireNonNull(target, "target");
        if (worldIdentity == null || !target.dimension().equals(dimension)) return false;
        if (!targets.containsKey(target.id()) && targets.size() >= MAX_TARGETS) {
            throw new IllegalStateException("World target limit reached");
        }
        targets.put(target.id(), target);
        return true;
    }

    public Target get(String id) {
        return targets.get(id);
    }

    public boolean remove(String id) {
        return targets.remove(id) != null;
    }

    public List<Target> snapshot() {
        List<Target> result = new ArrayList<>(targets.values());
        result.sort(Comparator.comparingInt(Target::priority).reversed()
                .thenComparing(Target::id));
        return List.copyOf(result);
    }

    public int size() {
        return targets.size();
    }

    public void clear() {
        targets.clear();
        worldIdentity = null;
        dimension = null;
    }
}
//#endif
