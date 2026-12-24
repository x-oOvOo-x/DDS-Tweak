package ddstweak.integration.dds.schematicinventory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable inventory view shared by the HUD, statistics and location consumers.
 * 库存来源、观测时间及覆盖状态随快照保存；历史库存不得充当已确认库存。
 */
public final class SchematicInventorySnapshot {
    public enum Source { CDA, INTEGRATED_SERVER, SERVUX, VANILLA_NBT, PASSIVE_CACHE, HISTORICAL, UNKNOWN }
    public enum Coverage { COMPLETE, PARTIAL, HISTORICAL }

    private static final long FRESHNESS_NANOS = 5_000_000_000L;
    public final InventoryQueryWire.Request request;
    public final Source source;
    public final Coverage coverage;
    public final List<Long> counts;
    public final List<InventoryQueryWire.Location> locations;
    public final boolean locationsTruncated;
    public final long observedSinceNanos, receivedNanos;

    SchematicInventorySnapshot(InventoryQueryWire.Request request, Source source, Coverage coverage,
                               List<Long> counts, List<InventoryQueryWire.Location> locations,
                               boolean locationsTruncated, long observedSinceNanos, long receivedNanos) {
        this.request = Objects.requireNonNull(request);
        this.source = Objects.requireNonNull(source);
        this.coverage = Objects.requireNonNull(coverage);
        if (coverage == Coverage.HISTORICAL && source != Source.HISTORICAL)
            throw new IllegalArgumentException("Historical snapshots must identify their aggregate source");
        if (coverage != Coverage.HISTORICAL
                && (source == Source.HISTORICAL || source == Source.PASSIVE_CACHE || source == Source.UNKNOWN))
            throw new IllegalArgumentException("Historical sources cannot confirm current inventory");
        if (counts.size() != request.targets.size())
            throw new IllegalArgumentException("Wrong count length");
        for (Long count : counts) {
            if (count == null || count < 0) throw new IllegalArgumentException("Invalid count");
        }
        this.counts = Collections.unmodifiableList(new ArrayList<>(counts));
        this.locations = Collections.unmodifiableList(new ArrayList<>(locations));
        this.locationsTruncated = locationsTruncated;
        this.observedSinceNanos = observedSinceNanos;
        this.receivedNanos = receivedNanos;
    }

    public boolean isFresh(long now) {
        return coverage != Coverage.HISTORICAL && isFreshAt(receivedNanos, now);
    }

    static boolean isFreshAt(long received, long now) {
        long elapsed = now - received;
        return elapsed >= 0 && elapsed < FRESHNESS_NANOS;
    }

    /** Coverage describes a bounded scan, not an atomic transaction over every container. */
    public boolean hasCompleteCoverage(long now) {
        return coverage == Coverage.COMPLETE && isFresh(now);
    }

    public long confirmedCount(int itemIndex, long now) {
        return isFresh(now) ? counts.get(itemIndex) : 0L;
    }
}
