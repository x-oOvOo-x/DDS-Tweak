package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.NavigableSet;
import java.util.TreeSet;

/**
 * Bounded snapshot for one world and dimension.
 * Scanner-created instances keep displayable observations before hidden ones,
 * and select nearer blocks within each priority in O(log N) per replacement.
 * The unranked constructor
 * preserves its insertion policy.
 */
public final class RedstoneScanResults {
    public static final int MAX_RESULTS = 512;

    private final Object worldIdentity;
    private final String dimension;
    private final int limit;
    private final BlockPos origin;
    private final Map<BlockPos, Candidate> found = new LinkedHashMap<>();
    private final NavigableSet<Candidate> ranked = new TreeSet<>(RedstoneScanResults::compare);
    private boolean invalidated;

    private record Candidate(RedstoneBlockObservation observation, int priority, long distanceSquared) {}

    public RedstoneScanResults(Object worldIdentity, String dimension, int limit) {
        this(worldIdentity, dimension, limit, null);
    }

    public RedstoneScanResults(Object worldIdentity, String dimension, int limit, BlockPos origin) {
        this.worldIdentity = Objects.requireNonNull(worldIdentity, "worldIdentity");
        if (dimension == null || dimension.isBlank()) throw new IllegalArgumentException("dimension is required");
        if (limit < 1 || limit > MAX_RESULTS) throw new IllegalArgumentException("invalid scan result limit");
        this.dimension = dimension;
        this.limit = limit;
        this.origin = origin == null ? null : origin.immutable();
    }

    public boolean put(RedstoneBlockObservation observation) {
        return put(observation, 1);
    }

    /** Displayable observations win; distance breaks ties within a priority. */
    public boolean put(RedstoneBlockObservation observation, int priority) {
        Objects.requireNonNull(observation, "observation");
        if (invalidated || !dimension.equals(observation.dimension())) return false;
        BlockPos pos = observation.position();
        Candidate incoming = new Candidate(observation, priority, distanceSquared(pos));
        Candidate previous = found.get(pos);
        if (previous == null && found.size() >= limit) {
            if (origin == null) return false;
            Candidate worst = ranked.last();
            if (compare(incoming, worst) >= 0) return false;
            ranked.pollLast();
            found.remove(worst.observation().position());
        }
        if (origin != null) {
            if (previous != null) ranked.remove(previous);
            ranked.add(incoming);
        }
        found.put(pos, incoming);
        return true;
    }

    private long distanceSquared(BlockPos pos) {
        if (origin == null) return 0;
        long dx = (long) pos.getX() - origin.getX();
        long dy = (long) pos.getY() - origin.getY();
        long dz = (long) pos.getZ() - origin.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    private static int compare(Candidate left, Candidate right) {
        int result = Integer.compare(left.priority(), right.priority());
        if (result != 0) return result;
        result = Long.compare(left.distanceSquared(), right.distanceSquared());
        if (result != 0) return result;
        BlockPos a = left.observation().position(), b = right.observation().position();
        result = Integer.compare(a.getX(), b.getX());
        if (result != 0) return result;
        result = Integer.compare(a.getY(), b.getY());
        return result != 0 ? result : Integer.compare(a.getZ(), b.getZ());
    }

    public boolean remove(BlockPos pos) {
        if (invalidated) return false;
        Candidate removed = found.remove(pos);
        if (removed != null && origin != null) ranked.remove(removed);
        return removed != null;
    }

    public List<RedstoneBlockObservation> snapshot(Object currentWorld, String currentDimension) {
        if (invalidated || currentWorld != worldIdentity || !dimension.equals(currentDimension)) return List.of();
        List<Candidate> candidates = origin == null
                ? new ArrayList<>(found.values()) : new ArrayList<>(ranked);
        return candidates.stream().map(Candidate::observation).toList();
    }

    public int size() {
        return found.size();
    }

    public void invalidate() {
        invalidated = true;
        found.clear();
        ranked.clear();
    }
}
//#endif
