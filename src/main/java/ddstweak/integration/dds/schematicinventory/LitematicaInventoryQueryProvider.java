package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.litematicareplace.runtime.LitematicaReplaceAvailability;
import ddstweak.feature.materialsupply.MaterialArea;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryStorage.MAX_POSITIONS_PER_CHUNK;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Bounded fallback inventory query through Litematica's existing Servux / vanilla-NBT pipeline.
 * 复用 Litematica 共享请求队列；仅查询已加载、可访问且已授权的数据，不改写同步设置。
 */
public final class LitematicaInventoryQueryProvider {
    private static final int MAX_SCAN_CHUNKS = 800;
    private static final int MAX_CONTAINERS = 256;
    private static final int MAX_NEARBY_CONTAINERS = 512;
    private static final int MAX_PENDING = 64;
    private static final int MAX_SHARED_QUEUE = 128;
    private static final int CHUNKS_PER_TICK = 2;
    private static final int REQUESTS_PER_TICK = 4;
    private static final int MAX_LOCATIONS = 256;
    private static final int MAX_LOCATION_TEXT = 24_000;
    private static final int MAX_RETIRED_REQUESTS = 4_096;
    private static final long SERVUX_DISCOVERY_NANOS = 5_000_000_000L;
    private static final long QUEUE_TIMEOUT_NANOS = 30_000_000_000L;
    private static final long RESPONSE_TIMEOUT_NANOS = 12_000_000_000L;
    private static final long RETIRED_REQUEST_NANOS = 60_000_000_000L;
    private static final long FAILURE_COOLDOWN_NANOS = 30_000_000_000L;
    private static final long NO_SOURCE_COOLDOWN_NANOS = 5_000_000_000L;
    private static final long SUCCESS_REFRESH_INTERVAL_NANOS = 30_000_000_000L;
    private static final long MAX_QUERY_DURATION_NANOS = 90_000_000_000L;

    private static final Map<BlockPos, Long> RETIRED_REQUESTS = new LinkedHashMap<>();
    private static Query active;
    private static SchematicInventorySnapshot snapshot;
    private static InventoryScopeStock scopeStock;
    private static Object snapshotConnection;
    private static String snapshotDimension;
    private static InventoryQueryWire.Request failedRequest;
    private static Object failedConnection;
    private static String failedDimension;
    private static long failedUntil;
    private static InventoryQueryWire.Request completedRequest;
    private static Object completedConnection;
    private static String completedDimension;
    private static long completedUntil;

    private LitematicaInventoryQueryProvider() {}

    public static synchronized void request(Minecraft mc, InventoryQueryWire.Request request) {
        if (request == null || mc == null || mc.level == null || mc.player == null
                || mc.getSingleplayerServer() != null
                || !SchematicInventoryData.enabled()) {
            stop();
            return;
        }

        long now = System.nanoTime();
        String dimension = mc.level.dimension().identifier().toString();
        Object connection = mc.getConnection();
        if (failedRequest != null && failedRequest.equals(request)
                && failedConnection == connection && dimension.equals(failedDimension) && now < failedUntil) return;
        if (completedRequest != null && completedRequest.equals(request)
                && completedConnection == connection && dimension.equals(completedDimension)
                && now < completedUntil) return;
        if (!FabricLoader.getInstance().isModLoaded("litematica")
                || !LitematicaReplaceAvailability.isSupported()) {
            failRequest(request, now, connection, dimension);
            return;
        }
        if (!LitematicaInventoryQueryAccess.syncEnabled()
                && !LitematicaInventoryQueryAccess.backupEnabled()) {
            failRequest(request, now, connection, dimension, NO_SOURCE_COOLDOWN_NANOS);
            return;
        }
        if (snapshot != null && snapshot.request.equals(request) && snapshot.isFresh(now)
                && snapshotConnection == connection && dimension.equals(snapshotDimension)) return;
        if (active != null && active.matches(mc, request)) return;

        cancelActive(now);
        snapshot = null;
        scopeStock = null;
        snapshotConnection = null;
        snapshotDimension = null;
        failedRequest = null;
        failedConnection = null;
        failedDimension = null;
        failedUntil = 0;
        completedRequest = null;
        completedConnection = null;
        completedDimension = null;
        completedUntil = 0;
        active = new Query(mc, request, now);
    }

    public static synchronized boolean owns(InventoryQueryWire.Request request) {
        Minecraft mc = Minecraft.getInstance();
        if (request == null || mc.level == null) return false;
        long now = System.nanoTime();
        Object connection = mc.getConnection();
        String dimension = mc.level.dimension().identifier().toString();
        return active != null && active.matches(mc, request)
                || snapshot != null && snapshot.request.equals(request) && snapshot.isFresh(now)
                    && snapshotConnection == connection && dimension.equals(snapshotDimension)
                || failedRequest != null && failedRequest.equals(request)
                    && failedConnection == connection && dimension.equals(failedDimension) && now < failedUntil
                || completedRequest != null && completedRequest.equals(request)
                    && completedConnection == connection && dimension.equals(completedDimension)
                    && now < completedUntil;
    }

    static synchronized boolean failed(InventoryQueryWire.Request request) {
        Minecraft mc = Minecraft.getInstance();
        return request != null && mc.level != null && request.equals(failedRequest)
                && mc.getConnection() == failedConnection
                && mc.level.dimension().identifier().toString().equals(failedDimension)
                && System.nanoTime() < failedUntil;
    }

    public static synchronized void tick(Minecraft mc) {
        Query query = active;
        if (query == null) return;
        if (!SchematicInventoryData.enabled()
                || mc == null || mc.level == null || mc.player == null
                || mc.getSingleplayerServer() != null
                || !query.matches(mc, query.request)) {
            stop();
            return;
        }

        long now = System.nanoTime();
        RETIRED_REQUESTS.entrySet().removeIf(entry -> entry.getValue() <= now);
        long elapsed = now - query.startedAt;
        if (elapsed >= MAX_QUERY_DURATION_NANOS) {
            if (query.successful > 0) stopAfterSourceFailure(query, now);
            else failActive(query, now);
            return;
        }
        boolean syncEnabled = LitematicaInventoryQueryAccess.syncEnabled();
        boolean servuxServer = LitematicaInventoryQueryAccess.hasServuxServer();
        boolean backupEnabled = LitematicaInventoryQueryAccess.backupEnabled();
        SchematicInventorySnapshot.Source selected = selectSource(
                syncEnabled, servuxServer, backupEnabled, elapsed);

        if (selected == null) {
            if ((!syncEnabled && !backupEnabled)
                    || (elapsed >= SERVUX_DISCOVERY_NANOS && !servuxServer && !backupEnabled)) {
                failActive(query, now, NO_SOURCE_COOLDOWN_NANOS);
            }
            return;
        }

        if (query.source != null && query.source != selected) {
            stopAfterSourceFailure(query, now);
            return;
        }
        query.expectedSource = selected;
        scan(query, mc, CHUNKS_PER_TICK);
        schedule(query, now, REQUESTS_PER_TICK);
        expirePending(query, now);
        if (active == query && query.isResolved()) finish(query, now);
    }

    static SchematicInventorySnapshot.Source selectSource(boolean syncEnabled, boolean servuxServer,
                                                           boolean backupEnabled, long elapsedNanos) {
        if (syncEnabled && servuxServer) return SchematicInventorySnapshot.Source.SERVUX;
        if (!syncEnabled && backupEnabled) return SchematicInventorySnapshot.Source.VANILLA_NBT;
        if (syncEnabled && backupEnabled && elapsedNanos >= SERVUX_DISCOVERY_NANOS)
            return SchematicInventorySnapshot.Source.VANILLA_NBT;
        return null;
    }

    public static synchronized SchematicInventorySnapshot snapshot(InventoryQueryWire.Request request) {
        Minecraft mc = Minecraft.getInstance();
        if (request == null || mc.level == null) return null;
        long now = System.nanoTime();
        String dimension = mc.level.dimension().identifier().toString();
        return snapshot != null && snapshot.request.equals(request) && snapshot.isFresh(now)
                && snapshotConnection == mc.getConnection() && dimension.equals(snapshotDimension)
                ? snapshot : null;
    }

    static synchronized InventoryScopeStock scopeStock(InventoryQueryWire.Request request) {
        return snapshot(request) != null ? scopeStock : null;
    }

    public static synchronized void stop() {
        cancelActive(System.nanoTime());
        snapshot = null;
        scopeStock = null;
        snapshotConnection = null;
        snapshotDimension = null;
        failedRequest = null;
        failedConnection = null;
        failedDimension = null;
        failedUntil = 0;
        completedRequest = null;
        completedConnection = null;
        completedDimension = null;
        completedUntil = 0;
    }

    public static synchronized void reset() {
        cancelActive(System.nanoTime());
        RETIRED_REQUESTS.clear();
        snapshot = null;
        scopeStock = null;
        snapshotConnection = null;
        snapshotDimension = null;
        failedRequest = null;
        failedConnection = null;
        failedDimension = null;
        failedUntil = 0;
        completedRequest = null;
        completedConnection = null;
        completedDimension = null;
        completedUntil = 0;
    }

    public static synchronized void onServuxRequest(BlockPos pos) {
        if (pos == null || !SchematicInventoryData.enabled()
                || !LitematicaInventoryQueryAccess.syncEnabled()
                || !LitematicaInventoryQueryAccess.hasServuxServer()) return;
        onRequestDispatched(pos, SchematicInventorySnapshot.Source.SERVUX);
    }

    public static synchronized void onVanillaQueryRequest(BlockPos pos) {
        if (pos == null || !SchematicInventoryData.enabled()
                || !LitematicaInventoryQueryAccess.backupEnabled()) return;
        onRequestDispatched(pos, SchematicInventorySnapshot.Source.VANILLA_NBT);
    }

    private static void onRequestDispatched(BlockPos pos, SchematicInventorySnapshot.Source source) {
        Query query = active;
        if (query == null) return;
        Pending pending = query.pending.get(pos);
        if (pending == null) return;

        long now = System.nanoTime();
        Long retiredUntil = RETIRED_REQUESTS.get(pos);
        if (retiredUntil != null && retiredUntil > now) return;
        if (query.source != null && query.source != source) {
            stopAfterSourceFailure(query, now);
            return;
        }

        query.source = source;
        query.expectedSource = source;
        pending.source = source;
        pending.sentAt = now;
    }

    /** Called after Litematica has applied a block-entity response to the loaded client entity. */
    public static synchronized void onBlockEntityData(BlockPos pos, boolean hasInventoryPayload,
                                                       BlockEntity entity) {
        if (pos == null || !SchematicInventoryData.enabled()) return;

        long now = System.nanoTime();
        Long retiredUntil = RETIRED_REQUESTS.get(pos);
        if (retiredUntil != null) {
            if (retiredUntil > now) {
                RETIRED_REQUESTS.remove(pos);
                return;
            }
            RETIRED_REQUESTS.remove(pos);
        }

        Query query = active;
        if (query == null) return;
        Pending pending = query.pending.get(pos);
        if (pending == null || pending.source == null) return;
        query.pending.remove(pos);
        query.resolved.add(pos);

        if (!hasInventoryPayload || entity == null) {
            stopAfterSourceFailure(query, now);
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !query.matches(mc, query.request)
                || mc.level.getBlockEntity(pos) != entity
                || !(entity instanceof BaseContainerBlockEntity)
                || !SchematicInventoryStorage.isStorageContainer(entity)) {
            query.incomplete = true;
            stopAfterSourceFailure(query, now);
            return;
        }

        BaseContainerBlockEntity base = (BaseContainerBlockEntity) entity;
        Container container = (Container) entity;
        if (entity instanceof RandomizableContainer
                && ((RandomizableContainer) entity).getLootTable() != null) {
            query.incomplete = true;
            stopAfterSourceFailure(query, now);
            return;
        }
        try {
            if (!base.canOpen(mc.player)) {
                query.incomplete = true;
                stopAfterSourceFailure(query, now);
                return;
            }
        } catch (RuntimeException error) {
            query.incomplete = true;
            stopAfterSourceFailure(query, now);
            return;
        }

        try {
            int size = container.getContainerSize();
            if (size < 1 || size > 54) {
                query.incomplete = true;
                stopAfterSourceFailure(query, now);
                return;
            }

            List<ItemStack> stacks = new ArrayList<>(size);
            for (int i = 0; i < size; i++) stacks.add(container.getItem(i));
            Map<String, Long> contents = new LinkedHashMap<>();
            if (!InventoryStackCounter.collectAll(stacks, contents)) {
                query.incomplete = true;
                if (query.successful == 0) stopAfterSourceFailure(query, now);
                return;
            }

            SchematicInventoryData.observe(query.dimension, pos.getX(), pos.getY(), pos.getZ(),
                    contents, pending.source, now);
            query.successful++;

            if (!query.request.nearby) query.allItems.add(contents);
            long[] nextTotals = query.totals.clone();
            Map<Integer, Long> matches = new LinkedHashMap<>();
            for (int i = 0; i < query.request.targets.size(); i++) {
                long count = contents.getOrDefault(query.request.targets.get(i), 0L);
                if (count > 0) {
                    nextTotals[i] = Math.addExact(nextTotals[i], count);
                    matches.put(i, count);
                }
            }
            System.arraycopy(nextTotals, 0, query.totals, 0, query.totals.length);
            query.addLocation(pos, matches);
        } catch (RuntimeException error) {
            query.incomplete = true;
        }
    }

    private static void scan(Query query, Minecraft mc, int budget) {
        while (!query.scanComplete && budget-- > 0) {
            ChunkCoordinate coordinate = query.chunks.get(query.nextChunk++);
            ChunkAccess chunkAccess = mc.level.getChunk(
                    coordinate.x, coordinate.z, ChunkStatus.FULL, false);
            if (!(chunkAccess instanceof LevelChunk)) {
                if (!query.request.nearby) query.incomplete = true;
                if (query.nextChunk >= query.chunks.size()) query.scanComplete = true;
                continue;
            }
            LevelChunk chunk = (LevelChunk) chunkAccess;

            List<BlockPos> positions = SchematicInventoryStorage.selectPositions(chunk.getBlockEntitiesPos(),
                    pos -> query.request.contains(query.dimension, pos.getX(), pos.getY(), pos.getZ())
                            && (!query.request.nearby || query.withinNearbyRange(pos)));
            if (positions.size() > MAX_POSITIONS_PER_CHUNK) {
                query.incomplete = true;
                positions = new ArrayList<>(positions.subList(0, MAX_POSITIONS_PER_CHUNK));
            }
            for (BlockPos raw : positions) {
                BlockPos pos = new BlockPos(raw.getX(), raw.getY(), raw.getZ());
                BlockEntity entity = mc.level.getBlockEntity(pos);
                if (entity == null) {
                    query.incomplete = true;
                    continue;
                }
                if (!SchematicInventoryStorage.isStorageContainer(entity)) continue;
                if (!query.discovered.add(pos)) continue;
                int maxContainers = query.request.nearby ? MAX_NEARBY_CONTAINERS : MAX_CONTAINERS;
                if (query.discovered.size() > maxContainers) {
                    query.discovered.remove(pos);
                    query.incomplete = true;
                    query.nextChunk = query.chunks.size();
                    break;
                }
                if (!(entity instanceof BaseContainerBlockEntity)) {
                    query.incomplete = true;
                    query.resolved.add(pos);
                    continue;
                }

                BaseContainerBlockEntity base = (BaseContainerBlockEntity) entity;
                if (entity instanceof RandomizableContainer
                        && ((RandomizableContainer) entity).getLootTable() != null) {
                    query.incomplete = true;
                    query.resolved.add(pos);
                    continue;
                }
                try {
                    if (!base.canOpen(mc.player)) {
                        query.incomplete = true;
                        query.resolved.add(pos);
                        continue;
                    }
                    int size = ((Container) entity).getContainerSize();
                    if (size < 1 || size > 54) {
                        query.incomplete = true;
                        query.resolved.add(pos);
                    }
                } catch (RuntimeException error) {
                    query.incomplete = true;
                    query.resolved.add(pos);
                }
            }
            if (query.nextChunk >= query.chunks.size()) query.scanComplete = true;
        }
    }

    private static void schedule(Query query, long now, int budget) {
        if (query.expectedSource == null) return;
        for (BlockPos pos : query.discovered) {
            if (budget <= 0 || query.pending.size() >= MAX_PENDING) return;
            if (query.resolved.contains(pos) || query.pending.containsKey(pos)) continue;

            Long retiredUntil = RETIRED_REQUESTS.get(pos);
            if (retiredUntil != null && retiredUntil > now) {
                query.incomplete = true;
                query.resolved.add(pos);
                continue;
            }
            RETIRED_REQUESTS.remove(pos);
            if (LitematicaInventoryQueryAccess.hasScheduled(pos)) {
                // Never take ownership of or remove another Litematica feature's queued request.
                query.incomplete = true;
                query.resolved.add(pos);
                continue;
            }
            if (LitematicaInventoryQueryAccess.pendingCount() >= MAX_SHARED_QUEUE) return;

            query.pending.put(pos, new Pending(now));
            LitematicaInventoryQueryAccess.schedule(pos);
            budget--;
        }
    }

    private static void expirePending(Query query, long now) {
        for (Map.Entry<BlockPos, Pending> entry : new ArrayList<>(query.pending.entrySet())) {
            Pending pending = entry.getValue();
            boolean queued = LitematicaInventoryQueryAccess.hasScheduled(entry.getKey());
            if (pending.sentAt == 0 && queued) {
                if (now - pending.queuedAt >= QUEUE_TIMEOUT_NANOS) {
                    expireOne(query, entry.getKey(), now);
                    return;
                }
                continue;
            }
            if (pending.sentAt == 0) pending.sentAt = now;
            if (now - pending.sentAt >= RESPONSE_TIMEOUT_NANOS) {
                expireOne(query, entry.getKey(), now);
                return;
            }
        }
    }

    private static void expireOne(Query query, BlockPos pos, long now) {
        query.incomplete = true;
        query.pending.remove(pos);
        query.resolved.add(pos);
        retire(pos, now);
        stopAfterSourceFailure(query, now);
    }

    private static void stopAfterSourceFailure(Query query, long now) {
        if (active != query) return;
        query.incomplete = true;
        for (BlockPos pos : query.pending.keySet()) retire(pos, now);
        query.pending.clear();
        query.resolved.addAll(query.discovered);
        finish(query, now);
    }

    private static void failActive(Query query, long now) {
        failActive(query, now, FAILURE_COOLDOWN_NANOS);
    }

    private static void failActive(Query query, long now, long cooldownNanos) {
        if (active != query) return;
        for (BlockPos pos : query.pending.keySet()) retire(pos, now);
        query.pending.clear();
        query.incomplete = true;
        active = null;
        failRequest(query.request, now, query.connection, query.dimension, cooldownNanos);
    }

    private static void finish(Query query, long now) {
        if (active != query) return;
        SchematicInventorySnapshot.Source source = query.source != null
                ? query.source : query.expectedSource;
        if (source != null && (query.discovered.isEmpty() || query.successful > 0)) {
            SchematicInventorySnapshot.Coverage coverage;
            if (query.discovered.isEmpty()) {
                coverage = query.incomplete
                        ? SchematicInventorySnapshot.Coverage.PARTIAL
                        : SchematicInventorySnapshot.Coverage.COMPLETE;
            } else {
                coverage = query.incomplete || query.successful != query.discovered.size()
                        ? SchematicInventorySnapshot.Coverage.PARTIAL
                        : SchematicInventorySnapshot.Coverage.COMPLETE;
            }
            snapshot = query.createSnapshot(source, coverage, now);
            scopeStock = query.allItems.finish(query.request, snapshot);
            snapshotConnection = query.connection;
            snapshotDimension = query.dimension;
            failedRequest = null;
            failedConnection = null;
            failedDimension = null;
            failedUntil = 0;
            completedRequest = query.request;
            completedConnection = query.connection;
            completedDimension = query.dimension;
            completedUntil = now + (query.request.nearby ? 5_000_000_000L : SUCCESS_REFRESH_INTERVAL_NANOS);
        } else {
            snapshot = null;
            scopeStock = null;
            snapshotConnection = null;
            snapshotDimension = null;
            failRequest(query.request, now, query.connection, query.dimension);
        }
        active = null;
    }

    private static void cancelActive(long now) {
        Query query = active;
        if (query == null) return;
        for (BlockPos pos : query.pending.keySet()) retire(pos, now);
        active = null;
    }

    private static void retire(BlockPos pos, long now) {
        if (!RETIRED_REQUESTS.containsKey(pos) && RETIRED_REQUESTS.size() >= MAX_RETIRED_REQUESTS) {
            java.util.Iterator<BlockPos> iterator = RETIRED_REQUESTS.keySet().iterator();
            if (iterator.hasNext()) {
                iterator.next();
                iterator.remove();
            }
        }
        RETIRED_REQUESTS.put(pos, now + RETIRED_REQUEST_NANOS);
    }

    private static void failRequest(InventoryQueryWire.Request request, long now,
                                    Object connection, String dimension) {
        failRequest(request, now, connection, dimension, FAILURE_COOLDOWN_NANOS);
    }

    private static void failRequest(InventoryQueryWire.Request request, long now,
                                    Object connection, String dimension, long cooldownNanos) {
        failedRequest = request;
        failedConnection = connection;
        failedDimension = dimension;
        failedUntil = now + cooldownNanos;
    }

    private static final class Pending {
        final long queuedAt;
        long sentAt;
        SchematicInventorySnapshot.Source source;
        Pending(long queuedAt) { this.queuedAt = queuedAt; }
    }

    private static final class ChunkCoordinate {
        final int x, z;
        ChunkCoordinate(int x, int z) { this.x = x; this.z = z; }
    }

    private static final class Query {
        final InventoryQueryWire.Request request;
        final Object connection;
        final String dimension;
        final long startedAt;
        final double originX, originY, originZ;
        final List<ChunkCoordinate> chunks = new ArrayList<>();
        final Set<BlockPos> discovered = new LinkedHashSet<>();
        final Set<BlockPos> resolved = new HashSet<>();
        final Map<BlockPos, Pending> pending = new LinkedHashMap<>();
        final long[] totals;
        final InventoryScopeStock.Accumulator allItems = new InventoryScopeStock.Accumulator();
        final List<InventoryQueryWire.Location> locations = new ArrayList<>();
        SchematicInventorySnapshot.Source expectedSource, source;
        int nextChunk, successful, locationTextLength;
        boolean scanComplete, incomplete, locationsTruncated;

        Query(Minecraft mc, InventoryQueryWire.Request request, long startedAt) {
            this.request = request;
            this.connection = mc.getConnection();
            this.dimension = mc.level.dimension().identifier().toString();
            this.originX = mc.player.getX();
            this.originY = mc.player.getY();
            this.originZ = mc.player.getZ();
            this.startedAt = startedAt;
            this.totals = new long[request.targets.size()];
            buildChunkList();
        }

        boolean matches(Minecraft mc, InventoryQueryWire.Request other) {
            return request.equals(other) && connection == mc.getConnection()
                    && dimension.equals(mc.level.dimension().identifier().toString());
        }

        boolean isResolved() {
            return scanComplete && pending.isEmpty() && resolved.size() == discovered.size();
        }

        void buildChunkList() {
            Map<Long, ChunkCoordinate> unique = new LinkedHashMap<>();
            if (request.nearby) {
                if (!dimension.equals(request.nearbyDimension)) {
                    incomplete = true;
                    scanComplete = true;
                    return;
                }
                int minX = ((int) Math.floor(originX - 64.0)) >> 4;
                int maxX = ((int) Math.floor(originX + 64.0)) >> 4;
                int minZ = ((int) Math.floor(originZ - 64.0)) >> 4;
                int maxZ = ((int) Math.floor(originZ + 64.0)) >> 4;
                for (int x = minX; x <= maxX; x++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        double nearestX = Math.max(x * 16.0, Math.min(originX, x * 16.0 + 16.0));
                        double nearestZ = Math.max(z * 16.0, Math.min(originZ, z * 16.0 + 16.0));
                        double dx = nearestX - originX, dz = nearestZ - originZ;
                        if (dx * dx + dz * dz > 64.0 * 64.0) continue;
                        long key = ((long) x << 32) ^ (z & 0xffffffffL);
                        unique.putIfAbsent(key, new ChunkCoordinate(x, z));
                    }
                }
            } else {
                outer:
                for (MaterialArea area : request.selectedAreas()) {
                    if (!dimension.equals(area.dimension)) { incomplete = true; continue; }
                    int minX = area.minX >> 4, maxX = area.maxX >> 4;
                    int minZ = area.minZ >> 4, maxZ = area.maxZ >> 4;
                    for (int x = minX; x <= maxX; x++) {
                        for (int z = minZ; z <= maxZ; z++) {
                            long key = ((long) x << 32) ^ (z & 0xffffffffL);
                            if (!unique.containsKey(key) && unique.size() >= MAX_SCAN_CHUNKS) {
                                incomplete = true;
                                break outer;
                            }
                            unique.putIfAbsent(key, new ChunkCoordinate(x, z));
                        }
                    }
                }
            }
            chunks.addAll(unique.values());
            if (request.nearby) {
                chunks.sort(Comparator.comparingDouble(chunk -> {
                    double dx = chunk.x * 16.0 + 8.0 - originX;
                    double dz = chunk.z * 16.0 + 8.0 - originZ;
                    return dx * dx + dz * dz;
                }));
            }
            scanComplete = chunks.isEmpty();
        }

        boolean withinNearbyRange(BlockPos pos) {
            double dx = pos.getX() + 0.5 - originX;
            double dy = pos.getY() + 0.5 - originY;
            double dz = pos.getZ() + 0.5 - originZ;
            return dx * dx + dy * dy + dz * dz <= 64.0 * 64.0;
        }

        void addLocation(BlockPos pos, Map<Integer, Long> matches) {
            if (!request.locate || matches.isEmpty()) return;
            StringBuilder row = new StringBuilder(dimension).append(',')
                    .append(pos.getX()).append(',').append(pos.getY()).append(',').append(pos.getZ());
            for (Map.Entry<Integer, Long> entry : matches.entrySet())
                row.append(',').append(entry.getKey()).append(':').append(entry.getValue());
            if (locations.size() >= MAX_LOCATIONS || locationTextLength + row.length() + 1 > MAX_LOCATION_TEXT) {
                locationsTruncated = true;
                return;
            }
            locations.add(new InventoryQueryWire.Location(
                    dimension, pos.getX(), pos.getY(), pos.getZ(), matches));
            locationTextLength += row.length() + 1;
        }

        SchematicInventorySnapshot createSnapshot(SchematicInventorySnapshot.Source source,
                                                   SchematicInventorySnapshot.Coverage coverage, long now) {
            List<Long> counts = new ArrayList<>(totals.length);
            for (long total : totals) counts.add(total);
            return new SchematicInventorySnapshot(request, source, coverage, counts,
                    Collections.unmodifiableList(new ArrayList<>(locations)), locationsTruncated, startedAt, now);
        }
    }
}
