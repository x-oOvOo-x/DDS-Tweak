//#if MC >= 12111
package ddstweak.feature.redstoneinspector;

import net.minecraft.core.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Bounded round-robin queue for refreshing live QC candidate states. */
final class RedstoneOverlayRefreshQueue {
    private final Deque<BlockPos> order = new ArrayDeque<>();
    private final Set<BlockPos> queued = new HashSet<>();

    void add(BlockPos position) {
        BlockPos key = Objects.requireNonNull(position, "position").immutable();
        if (queued.add(key)) order.addLast(key);
    }

    void remove(BlockPos position) {
        if (position != null && queued.remove(position)) order.remove(position);
    }

    /** One round-robin position without allocating a list on the hot tick path. */
    BlockPos next() {
        BlockPos position = order.pollFirst();
        if (position != null) order.addLast(position);
        return position;
    }

    /** Returns at most {@code limit} positions and rotates them to the queue tail. */
    List<BlockPos> nextBatch(int limit) {
        if (limit < 0) throw new IllegalArgumentException("limit must be non-negative");
        int count = Math.min(limit, order.size());
        List<BlockPos> batch = new ArrayList<>(count);
        for (int i = 0; i < count; i++) batch.add(next());
        return List.copyOf(batch);
    }

    void clear() {
        order.clear();
        queued.clear();
    }

    int size() {
        return order.size();
    }
}
//#endif
