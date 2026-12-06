package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reuses the immutable visible marker list while inputs have not changed.
 * 在玩家位置、筛选和可见状态不变时复用快照，避免每帧重建列表。
 */
final class RedstoneVisibleSnapshotCache {
    private BlockPos origin;
    private RedstoneScanFilter filter;
    private int horizontalRadius;
    private int verticalRadius;
    private long generation = Long.MIN_VALUE;
    private List<RedstoneBlockObservation> cached = List.of();

    List<RedstoneBlockObservation> snapshot(
            Map<BlockPos, RedstoneBlockObservation> observations,
            Map<BlockPos, RedstoneOverlayState> states,
            BlockPos currentOrigin, int horizontal, int vertical,
            RedstoneScanFilter currentFilter, long currentGeneration) {
        if (currentFilter == null) {
            clear();
            return cached;
        }
        if (origin != null && generation == currentGeneration
                && horizontalRadius == horizontal && verticalRadius == vertical
                && origin.equals(currentOrigin) && filter.equals(currentFilter)) {
            return cached;
        }

        List<RedstoneBlockObservation> visible = new ArrayList<>();
        for (RedstoneBlockObservation observation : observations.values()) {
            BlockPos pos = observation.position();
            if (states.containsKey(pos)
                    && RedstoneScanBounds.contains(pos, currentOrigin, horizontal, vertical)
                    && currentFilter.matches(observation.blockId(), observation.roles())) {
                visible.add(observation);
            }
        }
        cached = List.copyOf(visible);
        origin = currentOrigin.immutable();
        filter = currentFilter;
        horizontalRadius = horizontal;
        verticalRadius = vertical;
        generation = currentGeneration;
        return cached;
    }

    void clear() {
        cached = List.of();
        origin = null;
        filter = null;
        generation = Long.MIN_VALUE;
    }
}
//#endif
