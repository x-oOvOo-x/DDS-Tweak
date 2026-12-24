package ddstweak.integration.dds.schematicinventory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Serial demand scheduler for providers that own one active request.
 * 单活动请求的数据源按批次轮转；各批次独立保留实际观测时间。
 */
final class SchematicInventoryBatchScheduler {
    static final long BATCH_TIMEOUT = 135_000_000_000L;
    static final long MIN_BATCH_INTERVAL = 1_100_000_000L;
    static final long RETRY_INTERVAL = 30_000_000_000L;
    static final long LIVE_REFRESH_INTERVAL = 2_500_000_000L;
    static final long LOCATION_DISPLAY_TTL = BATCH_TIMEOUT + RETRY_INTERVAL;
    private static final int MAX_BATCHES = 512;
    private static final int MAX_DISPLAY_LOCATIONS = 512;

    interface Provider {
        void refresh(InventoryQueryWire.Request request);
        SchematicInventorySnapshot snapshot(InventoryQueryWire.Request request);
        default InventoryScopeStock scopeStock(InventoryQueryWire.Request request) { return null; }
        boolean failed(InventoryQueryWire.Request request);
        default boolean locationRejected(InventoryQueryWire.Request request) { return false; }
        void stop();
    }

    private final Provider provider;
    private final InventoryStockCache stock = new InventoryStockCache();
    private final Map<String, InventoryQueryWire.Request> targets = new HashMap<>();
    private final Map<InventoryQueryWire.Request, Long> nextAttempt = new HashMap<>();
    private final Set<InventoryQueryWire.Request> manualPending = new LinkedHashSet<>();
    private List<InventoryQueryWire.Request> batches = Collections.emptyList();
    private InventoryQueryWire.Request active;
    private List<InventoryQueryWire.Request> locationRequests = Collections.emptyList();
    private record Position(String dimension, int x, int y, int z) {}
    private record LocationKey(Position position, List<String> sourceTargets) {}
    private record SeenLocation(SchematicInventorySnapshot snapshot, InventoryQueryWire.Location location) {}
    private final Map<InventoryQueryWire.Request, LinkedHashMap<LocationKey, SeenLocation>> locationResults = new LinkedHashMap<>();
    private Object session;
    private long startedAt, lastRefresh, nextStart;
    private int cursor;
    private boolean startDelayed, paused, activeManual;
    private long lastManualRefresh;
    private boolean manualRequested;

    SchematicInventoryBatchScheduler(Provider provider) {
        this.provider = Objects.requireNonNull(provider);
    }

    /**
     * Identity must change on any connection/world replacement, even on the same address.
     * 连接或世界切换必须更换会话标识，不能沿用旧库存。
     */
    void setDemand(Object session, List<InventoryQueryWire.Request> requests) {
        Objects.requireNonNull(session);
        Objects.requireNonNull(requests);
        if (requests.size() > MAX_BATCHES) throw new IllegalArgumentException("Too many inventory batches");
        Set<String> stockIds = new HashSet<>();
        Set<String> locationIds = new HashSet<>();
        List<InventoryQueryWire.Request> locations = new ArrayList<>();
        for (InventoryQueryWire.Request request : requests) {
            Objects.requireNonNull(request);
            Set<String> seen = request.locate ? locationIds : stockIds;
            for (String id : request.targets)
                if (!seen.add(id)) throw new IllegalArgumentException("Duplicate inventory batch target");
            if (request.locate) locations.add(request);
        }
        if (this.session == session && batches.equals(requests)) {
            paused = false;
            return;
        }
        Map<InventoryQueryWire.Request, LinkedHashMap<LocationKey, SeenLocation>> retained = new LinkedHashMap<>();
        if (this.session == session && !paused) {
            for (InventoryQueryWire.Request request : locations) {
                LinkedHashMap<LocationKey, SeenLocation> matches = retainLocations(request);
                if (!matches.isEmpty()) retained.put(request, matches);
            }
        }
        List<InventoryQueryWire.Request> previousStock = batches.stream()
                .filter(batch -> !batch.locate).toList();
        List<InventoryQueryWire.Request> nextStock = requests.stream()
                .filter(batch -> !batch.locate).toList();
        if (this.session == session && !paused && previousStock.equals(nextStock)) {
            // Changing location batches must not restart a running stock scan.
            // 更新定位材料批次时，不打断正在进行的库存统计。
            if (active != null && active.locate && !locations.contains(active)) {
                if (activeManual) manualPending.add(active);
                provider.stop();
                active = null;
                activeManual = false;
                nextStart = lastRefresh + MIN_BATCH_INTERVAL;
                startDelayed = true;
            }
            for (InventoryQueryWire.Request previous : locationRequests)
                if (!locations.contains(previous)) nextAttempt.remove(previous);
            // Keep an explicit refresh pending if only the nearby centre moved.
            // 仅定位中心变化时迁移尚未开始的手动刷新批次。
            if (!manualPending.isEmpty()) {
                Set<InventoryQueryWire.Request> previous = new LinkedHashSet<>(manualPending);
                manualPending.clear();
                for (InventoryQueryWire.Request request : requests)
                    if (previous.contains(request) || request.locate && previous.stream().anyMatch(
                            old -> old.locate && sameLocationTargets(request, old))) manualPending.add(request);
            }
            locationRequests = List.copyOf(locations);
            locationResults.clear();
            locationResults.putAll(retained);
            batches = List.copyOf(requests);
            cursor = batches.isEmpty() ? 0 : Math.min(cursor, batches.size() - 1);
            return;
        }
        if (this.session != session) clear();
        else resetDemand();
        this.session = session;
        batches = Collections.unmodifiableList(new ArrayList<>(requests));
        locationRequests = List.copyOf(locations);
        locationResults.putAll(retained);
        for (InventoryQueryWire.Request request : batches)
            if (!request.locate)
                for (String id : request.targets) targets.put(id, request);
    }

    /**
     * Queue one explicit refresh without cancelling a running provider or discarding observations.
     * 手动刷新只排队，不取消当前扫描或清空已有观测。
     */
    boolean requestRefresh(long now) {
        if (paused || batches.isEmpty() || activeManual || !manualPending.isEmpty()
                || manualRequested && now - lastManualRefresh < LIVE_REFRESH_INTERVAL) return false;
        manualRequested = true;
        lastManualRefresh = now;
        // Location first; stock remains scoped to the existing binding.
        for (InventoryQueryWire.Request batch : batches) if (batch.locate) manualPending.add(batch);
        for (InventoryQueryWire.Request batch : batches) if (!batch.locate) manualPending.add(batch);
        return true;
    }

    void tick(long now) {
        if (paused) return;
        if (active != null) {
            SchematicInventorySnapshot value = provider.snapshot(active);
            boolean confirmed = value != null && active.equals(value.request) && value.isFresh(now);
            if (active.locate) {
                // Location-only scans may use other warehouses. Never credit those to the material list.
                if (confirmed && locationRequests.contains(active)) recordLocations(active, value, now);
            } else if (value != null && active.equals(value.request)
                    && (confirmed || value.coverage == SchematicInventorySnapshot.Coverage.HISTORICAL)) {
                stock.record(value);
            }
            InventoryScopeStock full = confirmed && !active.locate ? provider.scopeStock(active) : null;
            if (full != null && active.stockScope().equals(full.scope)) stock.record(full);
            else full = null;
            if (confirmed || provider.failed(active) || now - startedAt >= BATCH_TIMEOUT) {
                boolean rejected = active.locate && provider.locationRejected(active);
                if (rejected) locationResults.remove(active);
                long interval = confirmed ? refreshInterval(value)
                        : active.locate && !rejected ? LIVE_REFRESH_INTERVAL : RETRY_INTERVAL;
                nextAttempt.put(active, now + interval);
                if (full != null && !active.locate) {
                    for (InventoryQueryWire.Request batch : batches)
                        if (!batch.locate && batch.stockScope().equals(full.scope))
                            nextAttempt.put(batch, now + interval);
                    if (activeManual) manualPending.removeIf(batch -> !batch.locate && batch.stockScope().equals(active.stockScope()));
                }
                provider.stop();
                active = null;
                activeManual = false;
                nextStart = now + MIN_BATCH_INTERVAL;
                startDelayed = true;
                return;
            }
            if (now - lastRefresh >= MIN_BATCH_INTERVAL) {
                provider.refresh(active);
                lastRefresh = now;
            }
            return;
        }

        if (startDelayed && now - nextStart < 0) return;
        startDelayed = false;
        if (!manualPending.isEmpty()) {
            InventoryQueryWire.Request candidate = manualPending.iterator().next();
            manualPending.remove(candidate);
            active = candidate;
            activeManual = true;
            startedAt = lastRefresh = now;
            provider.refresh(active);
            return;
        }
        for (int i = 0; i < batches.size(); i++) {
            InventoryQueryWire.Request candidate = batches.get(cursor);
            cursor = (cursor + 1) % batches.size();
            Long retry = nextAttempt.get(candidate);
            if (retry != null && now - retry < 0) continue;
            InventoryScopeStock cached = candidate.locate ? null : stock.full(candidate, now);
            if (cached != null) {
                if (now - cached.receivedNanos < cached.refreshInterval) continue;
            }
            active = candidate;
            startedAt = lastRefresh = now;
            provider.refresh(active);
            return;
        }
    }

    static long refreshInterval(SchematicInventorySnapshot snapshot) {
        if (snapshot.source != SchematicInventorySnapshot.Source.CDA
                && snapshot.source != SchematicInventorySnapshot.Source.INTEGRATED_SERVER)
            return RETRY_INTERVAL;
        long duration = Math.max(0, snapshot.receivedNanos - snapshot.observedSinceNanos);
        return Math.max(LIVE_REFRESH_INTERVAL, Math.min(RETRY_INTERVAL, duration > RETRY_INTERVAL / 2
                ? RETRY_INTERVAL : duration * 2));
    }

    SchematicInventoryMaterialCount material(String item, int nativeAvailable, long now) {
        InventoryQueryWire.Request request = targets.get(item);
        return stock.material(request, item, nativeAvailable, now);
    }

    // Read the newly resolved scope rather than the previous tick's active stock demand.
    SchematicInventoryMaterialCount material(InventoryQueryWire.Request scope, String item,
                                              int nativeAvailable, long now) {
        return stock.material(scope != null && !scope.locate && scope.targets.contains(item) ? scope : null,
                item, nativeAvailable, now);
    }

    private static boolean sameLocationTargets(InventoryQueryWire.Request a, InventoryQueryWire.Request b) {
        return a.equals(b) || a.nearby && b.nearby
                && Objects.equals(a.nearbyDimension, b.nearbyDimension) && a.targets.equals(b.targets);
    }

    // A changing shortage set can repartition batches. Preserve positive observations only
    // for still-requested IDs, keeping the original snapshot and its index mapping.
    private LinkedHashMap<LocationKey, SeenLocation> retainLocations(InventoryQueryWire.Request request) {
        LinkedHashMap<LocationKey, SeenLocation> retained = new LinkedHashMap<>();
        Set<String> ids = new HashSet<>(request.targets);
        for (var previous : locationResults.entrySet()) {
            InventoryQueryWire.Request old = previous.getKey();
            if (!sameLocationTargets(request, old) && !(request.nearby && old.nearby
                    && Objects.equals(request.nearbyDimension, old.nearbyDimension)
                    && !Collections.disjoint(ids, old.targets))) continue;
            for (var entry : previous.getValue().entrySet()) {
                SeenLocation seen = entry.getValue();
                InventoryQueryWire.Location location = seen.location();
                Map<Integer, Long> matches = new LinkedHashMap<>();
                for (var match : location.matches.entrySet())
                    if (ids.contains(seen.snapshot().request.targets.get(match.getKey())))
                        matches.put(match.getKey(), match.getValue());
                if (matches.isEmpty()) continue;
                SeenLocation filtered = new SeenLocation(seen.snapshot(), new InventoryQueryWire.Location(
                        location.dimension, location.x, location.y, location.z, matches));
                SeenLocation existing = retained.get(entry.getKey());
                if (existing == null || existing.snapshot().receivedNanos <= seen.snapshot().receivedNanos)
                    retained.put(entry.getKey(), filtered);
            }
        }
        while (retained.size() > MAX_DISPLAY_LOCATIONS) retained.remove(retained.keySet().iterator().next());
        return retained;
    }

    private boolean displayFresh(SchematicInventorySnapshot value, long now) {
        long age = now - value.receivedNanos;
        // Multiple slow batches may legitimately take longer than one scan timeout to rotate.
        // 多批扫描轮转时按批次数扩大有界展示期限，不改变库存确认时效。
        long rotation = Math.max(LOCATION_DISPLAY_TTL, (batches.size() - 1L) * BATCH_TIMEOUT + RETRY_INTERVAL);
        return age >= 0 && age < Math.min(rotation, 900_000_000_000L);
    }

    private void recordLocations(InventoryQueryWire.Request request, SchematicInventorySnapshot value, long now) {
        var seen = locationResults.computeIfAbsent(request, ignored -> new LinkedHashMap<>());
        // Only a complete untruncated scan proves that omitted containers no longer match.
        // 只有完整且未截断的查询才能证明未返回的容器不再匹配。
        if (value.coverage == SchematicInventorySnapshot.Coverage.COMPLETE && !value.locationsTruncated)
            seen.clear();
        else seen.values().removeIf(entry -> !displayFresh(entry.snapshot(), now));
        for (InventoryQueryWire.Location location : value.locations) {
            Position position = new Position(location.dimension, location.x, location.y, location.z);
            seen.keySet().removeIf(key -> key.position().equals(position));
            seen.put(new LocationKey(position, value.request.targets), new SeenLocation(value, location));
        }
        while (seen.size() > MAX_DISPLAY_LOCATIONS) seen.remove(seen.keySet().iterator().next());
    }

    /**
     * Display cached positive observations independently of inventory confirmation.
     * 定位沿用有界的正向观测；数量确认仍使用原有新鲜度。
     */
    List<SchematicInventorySnapshot> locations(long now) {
        if (paused || locationRequests.isEmpty() || locationResults.isEmpty()) return List.of();
        List<SchematicInventorySnapshot> result = new ArrayList<>();
        for (InventoryQueryWire.Request request : locationRequests) {
            var seen = locationResults.get(request);
            if (seen == null) continue;
            Map<SchematicInventorySnapshot, List<InventoryQueryWire.Location>> groups = new LinkedHashMap<>();
            for (SeenLocation entry : seen.values())
                if (displayFresh(entry.snapshot(), now))
                    groups.computeIfAbsent(entry.snapshot(), ignored -> new ArrayList<>()).add(entry.location());
            for (var group : groups.entrySet()) {
                SchematicInventorySnapshot value = group.getKey();
                result.add(new SchematicInventorySnapshot(value.request, value.source, value.coverage,
                        value.counts, group.getValue(), value.locationsTruncated,
                        value.observedSinceNanos, value.receivedNanos));
            }
        }
        return Collections.unmodifiableList(result);
    }

    /** Compatibility lookup for a single material within multi-material location batches. */
    SchematicInventorySnapshot locations(String item, long now) {
        for (SchematicInventorySnapshot snapshot : locations(now)) {
            int index = snapshot.request.targets.indexOf(item);
            if (index >= 0 && snapshot.locations.stream().anyMatch(location -> location.matches.containsKey(index)))
                return snapshot;
        }
        return null;
    }

    /**
     * Close the consumer without discarding matching session-scoped snapshots.
     * 关闭界面只停止查询，保留同一会话与查询范围的快照。
     */
    void pause() {
        if (active != null) provider.stop();
        active = null;
        activeManual = false;
        manualPending.clear();
        locationResults.clear();
        paused = true;
    }

    void clear() {
        resetDemand();
        session = null;
        stock.clear();
    }

    private void resetDemand() {
        pause();
        paused = false;
        batches = Collections.emptyList();
        targets.clear();
        locationRequests = Collections.emptyList();
        locationResults.clear();
        nextAttempt.clear();
        manualRequested = false;
        lastManualRefresh = 0;
        cursor = 0;
        nextStart = 0;
        startDelayed = false;
    }
}
