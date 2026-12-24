package ddstweak.integration.dds.schematicinventory;

import java.util.Objects;

/**
 * Display-only readiness latch for one material row. A previously satisfied demand
 * must not flash during non-atomic player/warehouse transfers or stock refresh.
 * 只稳定高亮显示，不延长库存确认时效或参与实际备齐判断。
 */
final class SchematicInventoryHighlightState {
    static final long MAX_WAIT = SchematicInventoryBatchScheduler.BATCH_TIMEOUT
            + SchematicInventoryBatchScheduler.RETRY_INTERVAL;
    private String scope;
    private int previousNative;
    private long previousRequired, waitingSince, verifyAfter;
    private boolean initialized, initialWaiting, hidden, waiting, afterTransfer;

    boolean needsHighlight(String nextScope, long required, SchematicInventoryMaterialCount stock, long now) {
        if (!initialized || !Objects.equals(scope, nextScope)) {
            initialWaiting = nextScope != null;
            waitingSince = now;
            scope = nextScope;
            initialized = true;
            hidden = waiting = afterTransfer = false;
            previousNative = stock.nativeAvailable;
            previousRequired = required;
        }
        boolean nativeDropped = stock.nativeAvailable < previousNative;
        boolean requirementIncreased = required > previousRequired;
        previousNative = stock.nativeAvailable;
        previousRequired = required;

        if (stock.hasEnoughForHighlight(required)) {
            hidden = true;
            initialWaiting = waiting = afterTransfer = false;
            return false;
        }
        // On entry or a new binding, wait for its first live observation, not stale disk data.
        // 首次进入或改变绑定时等待实时库存观测；不根据磁盘历史判定备齐。
        if (initialWaiting) {
            if (!requirementIncreased && stock.status != SchematicInventoryMaterialCount.Status.COMPLETE
                    && stock.status != SchematicInventoryMaterialCount.Status.PARTIAL
                    && now - waitingSince < MAX_WAIT) return false;
            initialWaiting = false;
        }
        if (!hidden || scope == null || requirementIncreased) return show();
        if (!waiting) {
            if (!nativeDropped && stock.status == SchematicInventoryMaterialCount.Status.COMPLETE) return show();
            waiting = true;
            waitingSince = now;
        }
        if (nativeDropped) {
            afterTransfer = true;
            verifyAfter = now;
        }
        // A scan that began before the native drop may still contain pre-transfer stock.
        if (stock.status == SchematicInventoryMaterialCount.Status.COMPLETE
                && (!afterTransfer || stock.observedSinceNanos - verifyAfter >= 0)) return show();
        if (now - waitingSince >= MAX_WAIT) return show();
        return false;
    }

    private boolean show() {
        initialWaiting = hidden = waiting = afterTransfer = false;
        return true;
    }
}
