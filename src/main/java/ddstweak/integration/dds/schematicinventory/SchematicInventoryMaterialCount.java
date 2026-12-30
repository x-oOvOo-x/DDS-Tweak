package ddstweak.integration.dds.schematicinventory;

/**
 * Per-material view of native availability and the matching warehouse response.
 * 单项材料的原生可用量与对应仓库查询结果分开保存。
 */
public final class SchematicInventoryMaterialCount {
    public enum Status { UNKNOWN, HISTORICAL, STALE, PARTIAL, COMPLETE }

    public final int nativeAvailable;
    public final long confirmedWarehouse;
    public final long historicalWarehouse;
    public final Status status;
    final long observedSinceNanos;

    private SchematicInventoryMaterialCount(int nativeAvailable, long confirmedWarehouse,
                                            long historicalWarehouse, Status status, long observedSinceNanos) {
        this.nativeAvailable = nativeAvailable;
        this.confirmedWarehouse = confirmedWarehouse;
        this.historicalWarehouse = historicalWarehouse;
        this.status = status;
        this.observedSinceNanos = observedSinceNanos;
    }

    /**
     * Accept only the exact query and target, and never treat history as confirmed stock.
     * 仅消费与当前查询范围及目标物品一致的快照，历史库存不计入可用量。
     */
    public static SchematicInventoryMaterialCount from(int nativeAvailable, String item,
            InventoryQueryWire.Request expected, SchematicInventorySnapshot snapshot, long now) {
        if (nativeAvailable < 0) throw new IllegalArgumentException("Negative native availability");
        if (expected == null || snapshot == null || !expected.equals(snapshot.request))
            return new SchematicInventoryMaterialCount(nativeAvailable, 0, 0, Status.UNKNOWN, 0);
        int index = expected.targets.indexOf(item);
        if (index < 0)
            return new SchematicInventoryMaterialCount(nativeAvailable, 0, 0, Status.UNKNOWN, 0);
        return fromObservation(nativeAvailable, snapshot.counts.get(index), snapshot.coverage,
                snapshot.observedSinceNanos, snapshot.receivedNanos, now);
    }

    static SchematicInventoryMaterialCount fromObservation(int nativeAvailable, long count,
            SchematicInventorySnapshot.Coverage coverage, long received, long now) {
        return fromObservation(nativeAvailable, count, coverage, received, received, now);
    }

    static SchematicInventoryMaterialCount fromObservation(int nativeAvailable, long count,
            SchematicInventorySnapshot.Coverage coverage, long observedSince, long received, long now) {
        if (nativeAvailable < 0 || count < 0) throw new IllegalArgumentException("Negative availability");
        if (coverage == SchematicInventorySnapshot.Coverage.HISTORICAL)
            return new SchematicInventoryMaterialCount(nativeAvailable, 0, count, Status.HISTORICAL, observedSince);
        if (!SchematicInventorySnapshot.isFreshAt(received, now))
            return new SchematicInventoryMaterialCount(nativeAvailable, 0, count, Status.STALE, observedSince);
        return new SchematicInventoryMaterialCount(nativeAvailable, count, 0,
                coverage == SchematicInventorySnapshot.Coverage.COMPLETE ? Status.COMPLETE : Status.PARTIAL, observedSince);
    }

    /**
     * Litematica stores availability as int; saturate rather than overflow.
     * 原生可用量为 int，超出范围时饱和处理，避免溢出为负数。
     */
    SchematicInventoryMaterialCount withNativeAvailable(int count) {
        if (count < 0) throw new IllegalArgumentException("Negative native availability");
        return new SchematicInventoryMaterialCount(count, confirmedWarehouse, historicalWarehouse, status, observedSinceNanos);
    }

    public int availableForDisplay() {
        return addWarehouse(nativeAvailable);
    }

    private int addWarehouse(int current) {
        return addStock(current, confirmedWarehouse);
    }

    private static int addStock(int current, long stock) {
        if (current < 0) return current;
        return current + (int) Math.min(stock, Integer.MAX_VALUE - (long) current);
    }

    /**
     * Render only: stale and historical observations are explicitly approximate.
     * 仅用于显示；旧库存或历史库存必须标识，不参与原生备齐逻辑。
     */
    public String unconfirmedDisplayLabel() {
        return unconfirmedDisplayLabel(nativeAvailable);
    }

    // For partial or historical observations, the getter already includes other mods but not DT stock.
    // 部分或历史库存状态下，getter 已包含其他模组增量，但尚未包含 DT 库存。
    String unconfirmedDisplayLabel(int current) {
        if (current < 0) return null;
        return switch (status) {
            case COMPLETE, UNKNOWN -> null;
            case PARTIAL -> "≥" + addWarehouse(current);
            case STALE, HISTORICAL -> String.valueOf(addStock(current, historicalWarehouse));
        };
    }

    /**
     * Native list colors and hide-available cannot represent a partial stock state.
     * 原生列表无法区分部分库存的备齐状态，因此仅注入完整确认库存。
     */
    public int availableForNativeList() {
        return availableForNativeList(nativeAvailable);
    }

    int availableForNativeList(int current) {
        return status == Status.COMPLETE ? addWarehouse(current) : current;
    }

    // An identical entry already received COMPLETE stock through getCountAvailable().
    // 同一条目的完整库存已由 getter 累加，独立 HUD 条目和部分库存仅在显示时补入。
    int availableForHud(int current, boolean publishedEntry) {
        return publishedEntry && status == Status.COMPLETE ? current : addWarehouse(current);
    }

    /**
     * Partial or stale warehouse data cannot justify marking a material fully prepared.
     * 原生库存本身足够时保持原生行为，不能用部分或历史仓库库存误报备齐。
     */
    public boolean warehouseCompletesRequirement(long required) {
        if (required < 0) throw new IllegalArgumentException("Negative material requirement");
        return required > 0 && status == Status.COMPLETE && confirmedWarehouse > 0
                && nativeAvailable < required && confirmedWarehouse >= required - nativeAvailable;
    }

    /** A fresh, confirmed lower bound is sufficient to stop looking for more stock.
     * 仅用于定位显示；部分扫描仍不改变原生材料列表的完整确认语义。
     */
    boolean hasEnoughForHighlight(long required) {
        if (required < 0) throw new IllegalArgumentException("Negative material requirement");
        return nativeAvailable >= required || (status == Status.COMPLETE || status == Status.PARTIAL)
                && confirmedWarehouse >= required - nativeAvailable;
    }

    public boolean isPrepared(long required) {
        if (required < 0) throw new IllegalArgumentException("Negative material requirement");
        return nativeAvailable >= required || status == Status.COMPLETE
                && confirmedWarehouse >= required - nativeAvailable;
    }
}
