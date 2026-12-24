package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialArea;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryStorage.MAX_POSITIONS_PER_CHUNK;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Bounded, read-only integrated-server scan of already loaded chunks.
 * 单人模式只读已加载区块；每 tick 限额，不强制加载区块或生成战利品。
 */
public final class IntegratedServerInventoryScanner {
    private static final int CHUNKS_PER_STEP = 2, CONTAINERS_PER_STEP = 16;
    private static final int MAX_NEARBY_CONTAINERS = 512, NEARBY_RADIUS = 64;
    private static final int MAX_LOCATIONS = 256, MAX_LOCATION_TEXT = 24000;
    private static final long STEP_BUDGET_NANOS = 2_000_000L;
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("dds.schematic-inventory");
    private static final long DIAGNOSTIC_INTERVAL = 30_000_000_000L;
    private static long lastDiagnostic = Long.MIN_VALUE;
    private static volatile Job stockJob, locationJob;
    private static boolean locationTurn;

    private static Job job(boolean nearby) { return nearby ? locationJob : stockJob; }
    private static boolean current(Job job) { return job(job.request.locate) == job; }

    private IntegratedServerInventoryScanner() {}

    public static synchronized void request(Minecraft mc, InventoryQueryWire.Request request) {
        IntegratedServer server = mc == null ? null : mc.getSingleplayerServer();
        if (server == null || mc.player == null || request == null) {
            reset();
            return;
        }
        Job current = job(request.locate);
        if (current != null && current.server == server && current.request.equals(request)
                && (!current.finished || current.snapshot != null && current.snapshot.isFresh(System.nanoTime()))) return;
        Job next = new Job(server, mc.player.getUUID(), request);
        if (request.locate) locationJob = next;
        else stockJob = next;
    }

    public static void tick(Minecraft mc) {
        // Two independent lanes, one original step budget per client tick.
        // 两条扫描队列独立推进，但保持原每 tick 扫描预算。
        Job stock = stockJob, location = locationJob;
        boolean stockReady = stock != null && !stock.finished && !stock.pending;
        boolean locationReady = location != null && !location.finished && !location.pending;
        if ((stock != null && stock.pending) || (location != null && location.pending)) return;
        Job job = stockReady && (!locationReady || !locationTurn) ? stock : locationReady ? location : null;
        if (job == null) return;
        locationTurn = !job.request.locate;
        if (mc == null || mc.getSingleplayerServer() != job.server || mc.player == null
                || !mc.player.getUUID().equals(job.playerId)) {
            reset();
            return;
        }
        synchronized (job) {
            if (job.pending || job.finished) return;
            job.pending = true;
        }
        try {
            job.server.execute(() -> {
                try {
                    if (current(job)) job.step();
                } catch (RuntimeException error) {
                    job.markIncomplete("scan_exception");
                    job.failure = error;
                    job.finish();
                } finally {
                    job.pending = false;
                }
            });
        } catch (RuntimeException error) {
            reset();
        }
    }

    public static SchematicInventorySnapshot snapshot(InventoryQueryWire.Request request) {
        Job job = job(request.locate);
        SchematicInventorySnapshot value = job == null ? null : job.snapshot;
        return value != null && value.request.equals(request) && value.isFresh(System.nanoTime()) ? value : null;
    }

    static synchronized InventoryScopeStock scopeStock(InventoryQueryWire.Request request) {
        Job job = job(request.locate);
        return job != null && snapshot(request) != null ? job.scopeStock : null;
    }

    static synchronized void reset(boolean nearby) {
        if (nearby) locationJob = null;
        else stockJob = null;
    }

    public static synchronized void reset() {
        stockJob = locationJob = null;
        locationTurn = false;
    }

    /** Serialize server-thread observations with connection/world resets. */
    private static synchronized void recordObservation(Job job, String dimension, int x, int y, int z,
                                                        Map<String, Long> contents, long observedAt) {
        if (current(job)) SchematicInventoryData.observe(dimension, x, y, z, contents,
                SchematicInventorySnapshot.Source.INTEGRATED_SERVER, observedAt);
    }

    private static final class Position {
        final String dimension;
        final int x, y, z;
        Position(String dimension, BlockPos pos) {
            this.dimension = dimension; x = pos.getX(); y = pos.getY(); z = pos.getZ();
        }
        @Override public boolean equals(Object other) {
            if (!(other instanceof Position)) return false;
            Position p = (Position) other;
            return x == p.x && y == p.y && z == p.z && dimension.equals(p.dimension);
        }
        @Override public int hashCode() { return java.util.Objects.hash(dimension, x, y, z); }
    }

    private static final class AreaCursor {
        final MaterialArea area;
        final ServerLevel level;
        final int minChunkX, maxChunkX, minChunkZ, maxChunkZ;
        int chunkX, chunkZ, positionIndex;
        List<BlockPos> positions;
        AreaCursor(MaterialArea area, ServerLevel level) {
            this.area = area; this.level = level;
            minChunkX = area.minX >> 4; maxChunkX = area.maxX >> 4;
            minChunkZ = area.minZ >> 4; maxChunkZ = area.maxZ >> 4;
            chunkX = minChunkX; chunkZ = minChunkZ;
        }
        void nextChunk() {
            positions = null; positionIndex = 0;
            if (chunkZ < maxChunkZ) chunkZ++;
            else if (chunkX < maxChunkX) { chunkX++; chunkZ = minChunkZ; }
            else chunkX = maxChunkX + 1;
        }
        boolean done() { return chunkX > maxChunkX; }
        boolean contains(BlockPos pos) { return inside(area, pos); }
    }

    private static boolean inside(MaterialArea area, BlockPos pos) {
        return pos.getX() >= area.minX && pos.getX() <= area.maxX
                && pos.getY() >= area.minY && pos.getY() <= area.maxY
                && pos.getZ() >= area.minZ && pos.getZ() <= area.maxZ;
    }

    static List<BlockPos> areaPositions(MaterialArea area, Iterable<BlockPos> positions) {
        return SchematicInventoryStorage.selectPositions(positions, pos -> inside(area, pos));
    }

    private static final class NearbyCursor {
        final ServerLevel level;
        final String dimension;
        final double centerX, centerY, centerZ;
        final List<Long> chunks = new ArrayList<>();
        int chunkIndex, positionIndex;
        List<BlockPos> positions;

        NearbyCursor(ServerLevel level, ServerPlayer player) {
            this.level = level;
            this.dimension = level.dimension().identifier().toString();
            centerX = player.getX(); centerY = player.getY(); centerZ = player.getZ();
            int minChunkX = ((int) Math.floor(centerX - NEARBY_RADIUS)) >> 4;
            int maxChunkX = ((int) Math.floor(centerX + NEARBY_RADIUS)) >> 4;
            int minChunkZ = ((int) Math.floor(centerZ - NEARBY_RADIUS)) >> 4;
            int maxChunkZ = ((int) Math.floor(centerZ + NEARBY_RADIUS)) >> 4;
            for (int cx = minChunkX; cx <= maxChunkX; cx++) {
                for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                    double nearestX = Math.max(cx * 16.0, Math.min(centerX, cx * 16.0 + 16.0));
                    double nearestZ = Math.max(cz * 16.0, Math.min(centerZ, cz * 16.0 + 16.0));
                    double dx = nearestX - centerX, dz = nearestZ - centerZ;
                    if (dx * dx + dz * dz <= NEARBY_RADIUS * NEARBY_RADIUS)
                        chunks.add(((long) cx << 32) | (cz & 0xffffffffL));
                }
            }
            chunks.sort(Comparator.comparingDouble(key -> {
                int cx = (int) (key >> 32), cz = (int) (long) key;
                double dx = cx * 16.0 + 8.0 - centerX, dz = cz * 16.0 + 8.0 - centerZ;
                return dx * dx + dz * dz;
            }));
        }

        int chunkX() { return (int) (chunks.get(chunkIndex) >> 32); }
        int chunkZ() { return (int) (long) chunks.get(chunkIndex); }

        void nextChunk() { positions = null; positionIndex = 0; chunkIndex++; }
        boolean done() { return chunkIndex >= chunks.size(); }

        boolean exhausted() {
            return done() || chunkIndex == chunks.size() - 1 && positions != null && positionIndex >= positions.size();
        }

        boolean contains(BlockPos pos) {
            double dx = pos.getX() + 0.5 - centerX;
            double dy = pos.getY() + 0.5 - centerY;
            double dz = pos.getZ() + 0.5 - centerZ;
            return dx * dx + dy * dy + dz * dz <= NEARBY_RADIUS * NEARBY_RADIUS;
        }
    }

    // Evaluate at publication, even when the last container also exhausted the step budget.
    static SchematicInventorySnapshot.Coverage coverage(boolean incomplete, int nearbyCount, boolean exhausted) {
        return incomplete || nearbyCount >= MAX_NEARBY_CONTAINERS && !exhausted
                ? SchematicInventorySnapshot.Coverage.PARTIAL : SchematicInventorySnapshot.Coverage.COMPLETE;
    }

    private static final class Job {
        final IntegratedServer server;
        final UUID playerId;
        final InventoryQueryWire.Request request;
        final long started = System.nanoTime();
        final long[] totals;
        final InventoryScopeStock.Accumulator allItems = new InventoryScopeStock.Accumulator();
        final List<InventoryQueryWire.Location> locations = new ArrayList<>();
        final Set<Position> seen = new HashSet<>();
        final List<AreaCursor> cursors = new ArrayList<>();
        NearbyCursor nearby;
        int nearbyContainers;
        int areaIndex, locationTextLength;
        boolean initialized, incomplete, locationsTruncated;
        final Map<String, Integer> partialReasons = new LinkedHashMap<>();
        RuntimeException failure;

        void markIncomplete(String reason) {
            incomplete = true;
            if (!request.nearby) partialReasons.merge(reason, 1, Integer::sum);
        }
        volatile boolean pending, finished;
        volatile SchematicInventorySnapshot snapshot;
        InventoryScopeStock scopeStock;
        ServerPlayer player;

        Job(IntegratedServer server, UUID playerId, InventoryQueryWire.Request request) {
            this.server = server; this.playerId = playerId; this.request = request;
            totals = new long[request.targets.size()];
        }

        void step() {
            if (finished || !current(this)) return;
            if (!initialized) initialize();
            if (finished) return;
            long began = System.nanoTime();
            int chunks = 0, containers = 0;
            // Positions may span ticks. A loaded chunk reference must never outlive this step.
            LevelChunk chunk = null;
            while (current(this) && containers < CONTAINERS_PER_STEP
                    && System.nanoTime() - began < STEP_BUDGET_NANOS) {
                if (request.nearby) {
                    if (nearbyContainers >= MAX_NEARBY_CONTAINERS || nearby.done()) break;
                    if (nearby.positions == null || chunk == null) {
                        if (chunks >= CHUNKS_PER_STEP) break;
                        chunk = nearby.level.getChunkSource().getChunkNow(nearby.chunkX(), nearby.chunkZ());
                        chunks++;
                        if (chunk == null) {
                            if (nearby.positions != null) incomplete = true;
                            nearby.nextChunk();
                            continue;
                        }
                    }
                    if (nearby.positions == null) {
                        List<BlockPos> positions = SchematicInventoryStorage.selectPositions(
                                chunk.getBlockEntitiesPos(), nearby::contains);
                        if (positions.size() > MAX_POSITIONS_PER_CHUNK) {
                            markIncomplete("nearby_container_limit");
                            positions = new ArrayList<>(positions.subList(0, MAX_POSITIONS_PER_CHUNK));
                        }
                        nearby.positions = positions;
                        if (nearby.positions.isEmpty()) nearby.nextChunk();
                        continue;
                    }
                    if (nearby.positionIndex >= nearby.positions.size()) { nearby.nextChunk(); continue; }
                    BlockPos pos = nearby.positions.get(nearby.positionIndex++);
                    if (!nearby.contains(pos)) continue;
                    Position key = new Position(nearby.dimension, pos);
                    if (!seen.add(key)) continue;
                    BlockEntity entity = chunk.getBlockEntity(pos);
                    if (entity == null) { incomplete = true; continue; }
                    if (!SchematicInventoryStorage.isStorageContainer(entity)) continue;
                    containers++; nearbyContainers++;
                    readContainer(nearby.dimension, (Container) entity, entity);
                    continue;
                }

                if (areaIndex >= cursors.size()) break;
                AreaCursor cursor = cursors.get(areaIndex);
                if (cursor.done()) { areaIndex++; continue; }
                if (cursor.positions == null || chunk == null) {
                    if (chunks >= CHUNKS_PER_STEP) break;
                    chunk = cursor.level.getChunkSource().getChunkNow(cursor.chunkX, cursor.chunkZ);
                    chunks++;
                    if (chunk == null) { markIncomplete("unloaded_chunk"); cursor.nextChunk(); continue; }
                }
                if (cursor.positions == null) {
                    List<BlockPos> positions = areaPositions(cursor.area, chunk.getBlockEntitiesPos());
                    if (positions.size() > MAX_POSITIONS_PER_CHUNK) {
                        markIncomplete("area_container_limit");
                        positions = new ArrayList<>(positions.subList(0, MAX_POSITIONS_PER_CHUNK));
                    }
                    cursor.positions = positions;
                    cursor.positionIndex = 0;
                    if (positions.isEmpty()) cursor.nextChunk();
                    continue;
                }
                if (cursor.positionIndex >= cursor.positions.size()) { cursor.nextChunk(); continue; }
                BlockPos pos = cursor.positions.get(cursor.positionIndex++);
                if (!cursor.contains(pos)) continue;
                Position key = new Position(cursor.area.dimension, pos);
                if (!seen.add(key)) continue;
                BlockEntity entity = chunk.getBlockEntity(pos);
                if (!SchematicInventoryStorage.isStorageContainer(entity)) continue;
                containers++;
                readContainer(cursor.area.dimension, (Container) entity, entity);
            }
            if (current(this) && (request.nearby ? nearby.done() || nearbyContainers >= MAX_NEARBY_CONTAINERS
                    : areaIndex >= cursors.size())) finish();
        }

        private void initialize() {
            initialized = true;
            player = server.getPlayerList().getPlayer(playerId);
            if (player == null) { markIncomplete("player_missing"); finish(); return; }
            if (request.nearby) {
                nearby = new NearbyCursor(player.level(), player);
                return;
            }
            Map<String, ServerLevel> levels = new HashMap<>();
            for (ServerLevel level : server.getAllLevels())
                levels.put(level.dimension().identifier().toString(), level);
            for (MaterialArea area : request.selectedAreas()) {
                ServerLevel level = levels.get(area.dimension);
                if (level == null) { markIncomplete("dimension_missing"); continue; }
                cursors.add(new AreaCursor(area, level));
            }
            if (cursors.isEmpty()) finish();
        }

        private void readContainer(String dimension, Container container, BlockEntity entity) {
            if (!(entity instanceof BaseContainerBlockEntity)) { markIncomplete("unsupported_container"); return; }
            if (entity instanceof RandomizableContainer
                    && ((RandomizableContainer) entity).getLootTable() != null) {
                markIncomplete("pending_loot");
                return;
            }
            BaseContainerBlockEntity base = (BaseContainerBlockEntity) entity;
            try {
                if (!base.canOpen(player)) { markIncomplete("locked_container"); return; }
            } catch (RuntimeException error) {
                markIncomplete("access_exception");
                failure = error;
                return;
            }
            int size = container.getContainerSize();
            if (size < 0 || size > 54) { markIncomplete("unsupported_size"); return; }
            List<ItemStack> stacks = new ArrayList<>(size);
            try {
                for (int i = 0; i < size; i++) stacks.add(container.getItem(i));
            } catch (RuntimeException error) {
                markIncomplete("read_exception");
                failure = error;
                return;
            }
            if (SchematicInventoryQcaCompat.hasLeasedStack(stacks)) {
                markIncomplete("qca_lease");
                return;
            }
            Map<String, Long> contents = new LinkedHashMap<>();
            boolean complete = InventoryStackCounter.collectReadable(stacks, contents);
            if (!complete) markIncomplete("unreadable_stack");

            // Partial contents are a live lower bound, never a complete physical observation.
            // 部分扫描仅用于当前下限统计，不覆盖历史中的完整物理容器观测。
            if (complete) recordObservation(this, dimension, entity.getBlockPos().getX(),
                    entity.getBlockPos().getY(), entity.getBlockPos().getZ(), contents, System.nanoTime());

            if (!request.nearby) allItems.add(contents);
            long[] next = totals.clone();
            Map<Integer, Long> matches = new LinkedHashMap<>();
            for (int i = 0; i < request.targets.size(); i++) {
                long count = contents.getOrDefault(request.targets.get(i), 0L);
                if (count == 0) continue;
                try { next[i] = Math.addExact(next[i], count); }
                catch (ArithmeticException error) { markIncomplete("count_overflow"); return; }
                matches.put(i, count);
            }
            System.arraycopy(next, 0, totals, 0, totals.length);
            if (!request.locate || matches.isEmpty()) return;
            StringBuilder row = new StringBuilder(dimension).append(',')
                    .append(entity.getBlockPos().getX()).append(',')
                    .append(entity.getBlockPos().getY()).append(',')
                    .append(entity.getBlockPos().getZ());
            for (Map.Entry<Integer, Long> match : matches.entrySet())
                row.append(',').append(match.getKey()).append(':').append(match.getValue());
            if (locations.size() >= MAX_LOCATIONS || locationTextLength + row.length() + 1 > MAX_LOCATION_TEXT) {
                locationsTruncated = true;
                return;
            }
            locations.add(new InventoryQueryWire.Location(dimension,
                    entity.getBlockPos().getX(), entity.getBlockPos().getY(), entity.getBlockPos().getZ(), matches));
            locationTextLength += row.length() + 1;
        }

        void finish() {
            synchronized (IntegratedServerInventoryScanner.class) {
                if (finished) return;
                List<Long> counts = new ArrayList<>(totals.length);
                for (long count : totals) counts.add(count);
                if (current(this)) {
                    snapshot = new SchematicInventorySnapshot(request, SchematicInventorySnapshot.Source.INTEGRATED_SERVER,
                            coverage(incomplete, nearbyContainers, nearby == null || nearby.exhausted()),
                            counts, locations, locationsTruncated, started, System.nanoTime());
                    scopeStock = request.nearby ? null : allItems.finish(request, snapshot);
                    long now = System.nanoTime();
                    if (!request.nearby && incomplete && (lastDiagnostic == Long.MIN_VALUE
                            || now - lastDiagnostic >= DIAGNOSTIC_INTERVAL)) {
                        lastDiagnostic = now;
                        if (failure == null)
                            LOGGER.warn("Bound schematic inventory scan partial: {}; shulkerCapacity={}",
                                    partialReasons, SchematicInventoryQcaCompat.shulkerCapacity());
                        else
                            LOGGER.warn("Bound schematic inventory scan partial: {}; shulkerCapacity={}",
                                    partialReasons, SchematicInventoryQcaCompat.shulkerCapacity(), failure);
                    }
                }
                finished = true;
            }
        }
    }
}
