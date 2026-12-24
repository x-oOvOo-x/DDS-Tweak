package ddstweak.integration.dds.schematicinventory;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

/**
 * Positive shortages captured for one HUD render, in the native sorted order.
 * 单帧内筛选、测宽和绘制共享正缺口，不保留已备齐行。
 */
final class SchematicInventoryHudFrame<T> {
    // Hold only a previously hidden row across one slow refresh. Never credit stale stock.
    // 只延续同一轮已隐藏的行，不把历史库存用于备齐、通知或取材。
    record ReadyRow(String scope, long observedSince, long lastFresh, long required, int nativeCount) {
        static ReadyRow update(ReadyRow previous, String scope, SchematicInventoryMaterialCount stock,
                               long required, long now) {
            if (scope == null || required <= stock.nativeAvailable) return null;
            if (stock.hasEnoughForHighlight(required))
                return new ReadyRow(scope, stock.observedSinceNanos, now, required, stock.nativeAvailable);
            return previous != null && previous.scope.equals(scope) && previous.holds(stock, required, now)
                    ? previous : null;
        }

        boolean holds(SchematicInventoryMaterialCount stock, long demand, long now) {
            return stock.status == SchematicInventoryMaterialCount.Status.STALE
                    && observedSince == stock.observedSinceNanos && demand <= required
                    && stock.nativeAvailable >= nativeCount && now - lastFresh >= 0
                    && now - lastFresh < SchematicInventoryBatchScheduler.RETRY_INTERVAL + 5_000_000_000L;
        }
    }

    private final Map<T, Integer> shortages = new IdentityHashMap<>();

    List<T> select(List<T> candidates, int maxRows, ToLongFunction<T> shortage) {
        clear();
        List<T> rows = new ArrayList<>();
        for (T entry : candidates) {
            if (rows.size() >= maxRows) break;
            long missing = shortage.applyAsLong(entry);
            if (missing <= 0) continue;
            rows.add(entry);
            shortages.put(entry, (int) Math.min(Integer.MAX_VALUE, missing));
        }
        return rows;
    }

    int count(T entry, int nativeCount) {
        return shortages.getOrDefault(entry, nativeCount);
    }

    void clear() {
        shortages.clear();
    }
}
