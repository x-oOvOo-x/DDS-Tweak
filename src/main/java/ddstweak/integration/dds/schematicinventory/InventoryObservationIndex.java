package ddstweak.integration.dds.schematicinventory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Physical inventory observations keyed by dimension and block position.
 * Each newer observation replaces the old one; the index never implies full coverage.
 * 按维度和坐标记录物理容器；新观测覆盖旧记录，不代表已扫描完整区域。
 */
public final class InventoryObservationIndex {
    public static final int MAX_CONTAINERS = 10_000, MAX_ITEM_ENTRIES = 250_000;
    public static final int MAX_ITEMS_PER_CONTAINER = 4096;
    public static final long MAX_AGE_MILLIS = 30L * 24 * 60 * 60 * 1000;
    public static final long MAX_AGE_NANOS = MAX_AGE_MILLIS * 1_000_000L;

    private static final long NANOS_PER_MILLI = 1_000_000L;

    private record Position(String dimension, int x, int y, int z) {}
    private record Observation(Map<String, Long> counts, long observedAt, SchematicInventorySnapshot.Source source) {}

    public record PersistedObservation(String dimension, int x, int y, int z,
                                       Map<String, Long> counts, long observedAtMillis,
                                       SchematicInventorySnapshot.Source source) {
        public PersistedObservation {
            counts = Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(counts)));
            source = Objects.requireNonNull(source);
            if (source == SchematicInventorySnapshot.Source.CDA
                    || source == SchematicInventorySnapshot.Source.HISTORICAL)
                throw new IllegalArgumentException("Aggregate sources cannot identify a physical observation");
        }

        public PersistedObservation(String dimension, int x, int y, int z,
                                    Map<String, Long> counts, long observedAtMillis) {
            this(dimension, x, y, z, counts, observedAtMillis, SchematicInventorySnapshot.Source.UNKNOWN);
        }
    }

    public record PersistentSnapshot(long revision, List<PersistedObservation> observations) {
        public PersistentSnapshot {
            observations = Collections.unmodifiableList(new ArrayList<>(observations));
        }
    }

    private final Map<Position, Observation> records = new LinkedHashMap<>();
    private int entries;
    private long revision;

    /**
     * A known empty inventory is a valid replacement. Failed reads must be forgotten,
     * never stored as an empty container.
     * 已确认空箱可以覆盖旧记录；读取失败必须失效旧记录，不能伪装为空箱。
     */
    public synchronized boolean observe(String dimension, int x, int y, int z,
                                        Map<String, Long> counts, long observedAt) {
        return observe(dimension, x, y, z, counts,
                SchematicInventorySnapshot.Source.PASSIVE_CACHE, observedAt);
    }

    public synchronized boolean observe(String dimension, int x, int y, int z,
                                        Map<String, Long> counts, SchematicInventorySnapshot.Source source,
                                        long observedAt) {
        if (source == null || source == SchematicInventorySnapshot.Source.CDA
                || source == SchematicInventorySnapshot.Source.HISTORICAL)
            throw new IllegalArgumentException("Invalid physical inventory source");
        if (dimension == null || !dimension.matches("[a-z0-9._-]+:[a-z0-9/._-]+")
                || dimension.length() > 128 || x < -30000000 || x > 30000000
                || z < -30000000 || z > 30000000 || y < -2048 || y > 2047
                || counts == null || counts.size() > MAX_ITEMS_PER_CONTAINER)
            throw new IllegalArgumentException("Invalid physical inventory observation");

        Position position = new Position(dimension, x, y, z);
        Observation previous = records.get(position);
        if (previous != null && observedAt - previous.observedAt() < 0) return false;

        Map<String, Long> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Long> entry : counts.entrySet()) {
            String item = entry.getKey();
            Long count = entry.getValue();
            if (item == null || item.length() > 128 || !item.matches("[a-z0-9._-]+:[a-z0-9/._-]+")
                    || count == null || count < 0 || count > Integer.MAX_VALUE)
                throw new IllegalArgumentException("Invalid observed item");
            if (count != 0) copy.put(item, count);
        }

        if (previous != null) {
            records.remove(position);
            entries -= previous.counts().size();
        }
        while (records.size() >= MAX_CONTAINERS || entries + copy.size() > MAX_ITEM_ENTRIES) {
            Iterator<Observation> oldest = records.values().iterator();
            entries -= oldest.next().counts().size();
            oldest.remove();
        }
        records.put(position, new Observation(Collections.unmodifiableMap(copy), observedAt, source));
        entries += copy.size();
        revision++;
        return true;
    }

    /** A newer complete physical read can disprove a retained positive location.
     * 更新的完整物理读取可以撤销保留的正向定位。
     */
    synchronized boolean disprovesLocation(String dimension, int x, int y, int z,
                                           java.util.Set<String> targets, long scanStarted) {
        Observation observation = records.get(new Position(dimension, x, y, z));
        if (observation == null) return false;
        return (observation.source() == SchematicInventorySnapshot.Source.INTEGRATED_SERVER
                || observation.source() == SchematicInventorySnapshot.Source.SERVUX
                || observation.source() == SchematicInventorySnapshot.Source.VANILLA_NBT)
                && observation.observedAt() - scanStarted >= 0
                && Collections.disjoint(observation.counts().keySet(), targets);
    }

    public synchronized void forget(String dimension, int x, int y, int z) {
        Observation previous = records.remove(new Position(dimension, x, y, z));
        if (previous != null) {
            entries -= previous.counts().size();
            revision++;
        }
    }

    public synchronized void clear() {
        records.clear();
        entries = 0;
        revision++;
    }

    public synchronized long revision() { return revision; }

    /** Remove future-dated and expired observations from the in-memory index. */
    public synchronized int pruneExpired(long nowNanos) {
        int removed = 0;
        Iterator<Map.Entry<Position, Observation>> iterator = records.entrySet().iterator();
        while (iterator.hasNext()) {
            Observation observation = iterator.next().getValue();
            long age = nowNanos - observation.observedAt();
            if (age < 0 || age > MAX_AGE_NANOS) {
                entries -= observation.counts().size();
                iterator.remove();
                removed++;
            }
        }
        if (removed != 0) revision++;
        return removed;
    }

    /**
     * Capture an immutable, revision-consistent persistence view. Monotonic time is
     * converted to epoch milliseconds using the current process clocks; raw nanoTime
     * values are never written to disk.
     */
    public synchronized PersistentSnapshot persistentSnapshot(long nowNanos, long nowMillis) {
        pruneExpired(nowNanos);
        List<PersistedObservation> result = new ArrayList<>(records.size());
        for (Map.Entry<Position, Observation> entry : records.entrySet()) {
            Position position = entry.getKey();
            Observation observation = entry.getValue();
            long ageMillis = (nowNanos - observation.observedAt()) / NANOS_PER_MILLI;
            long observedAtMillis = nowMillis - ageMillis;
            if (observedAtMillis <= 0) continue;
            result.add(new PersistedObservation(position.dimension(), position.x(), position.y(),
                    position.z(), observation.counts(), observedAtMillis, observation.source()));
        }
        return new PersistentSnapshot(revision, result);
    }

    /**
     * Restore observations by translating persisted wall-clock age into this process'
     * monotonic clock. Expired or future-dated records are discarded.
     */
    public synchronized int restorePersistent(List<PersistedObservation> saved,
                                               long nowNanos, long nowMillis) {
        clear();
        int restored = 0;
        for (PersistedObservation observation : saved) {
            long ageMillis = nowMillis - observation.observedAtMillis();
            if (ageMillis < 0 || ageMillis > MAX_AGE_MILLIS) continue;
            long observedAt = nowNanos - ageMillis * NANOS_PER_MILLI;
            if (observe(observation.dimension(), observation.x(), observation.y(), observation.z(),
                    observation.counts(), observation.source(), observedAt)) restored++;
        }
        return restored;
    }

    /**
     * Build only on demand or after an index revision, never from a render hook.
     * 只在查询需求或索引变动时重算，不在渲染调用中遍历库存。
     */
    public synchronized SchematicInventorySnapshot historical(InventoryQueryWire.Request request, long now) {
        Objects.requireNonNull(request);
        pruneExpired(now);
        long[] counts = new long[request.targets.size()];
        Map<String, Integer> targets = new LinkedHashMap<>();
        for (int i = 0; i < request.targets.size(); i++) targets.put(request.targets.get(i), i);
        List<InventoryQueryWire.Location> locations = new ArrayList<>();
        boolean truncated = false, observed = false;
        long oldest = now;
        for (Map.Entry<Position, Observation> entry : records.entrySet()) {
            Position position = entry.getKey();
            if (!request.contains(position.dimension(), position.x(), position.y(), position.z())) continue;
            Observation observation = entry.getValue();
            if (now - observation.observedAt() < 0) continue;
            observed = true;
            if (now - observation.observedAt() > now - oldest) oldest = observation.observedAt();
            Map<Integer, Long> matches = request.locate && locations.size() < MAX_LOCATIONS
                    ? new LinkedHashMap<>() : null;
            boolean matched = false;
            for (Map.Entry<String, Long> item : observation.counts().entrySet()) {
                Integer index = targets.get(item.getKey());
                if (index == null) continue;
                counts[index] += item.getValue();
                matched = true;
                if (matches != null) matches.put(index, item.getValue());
            }
            if (request.locate && matched) {
                if (matches == null) truncated = true;
                else locations.add(new InventoryQueryWire.Location(position.dimension(), position.x(),
                        position.y(), position.z(), matches));
            }
        }
        if (!observed) return null;
        List<Long> totals = new ArrayList<>(counts.length);
        for (long count : counts) totals.add(count);
        return new SchematicInventorySnapshot(request, SchematicInventorySnapshot.Source.HISTORICAL,
                SchematicInventorySnapshot.Coverage.HISTORICAL, totals, locations, truncated, oldest, now);
    }

    private static final int MAX_LOCATIONS = 256;
}
