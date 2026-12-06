package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import ddstweak.core.world.scan.LoadedBlockScanTask;
import ddstweak.core.world.scan.ScanTaskQueue;
import ddstweak.core.world.scan.WorldScanScheduler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * A bounded, cooperative Redstone Inspector discovery request.
 * Results are snapshot observations; updates and overlays are an R2-B concern.
 */
public final class RedstoneScanJob {
    private static final int MAX_CACHED_STATES = 2048;
    private static final int MAX_DISCOVERY_MATCHES = 4096;

    private final LoadedBlockScanTask scan;
    private final ScanTaskQueue.Handle handle;
    private final RedstoneScanResults results;

    private RedstoneScanJob(LoadedBlockScanTask scan,
                            ScanTaskQueue.Handle handle, RedstoneScanResults results) {
        this.scan = scan;
        this.handle = handle;
        this.results = results;
    }

    public static RedstoneScanJob start(ClientLevel level, BlockPos origin,
                                       int horizontalRadius, int verticalRadius, int maxResults,
                                       RedstoneScanFilter filter) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread() || level == null || level != mc.level) {
            throw new IllegalStateException("Redstone scan must run in the active client world");
        }
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(filter, "filter");

        RedstoneScanResults results = new RedstoneScanResults(level, level.dimension().toString(), maxResults, origin);
        Map<BlockState, Boolean> knownStates = new IdentityHashMap<>();
        Predicate<BlockState> matches = state -> {
            Boolean cached = knownStates.get(state);
            if (cached != null) return cached;
            String blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            Set<RedstoneRole> roles = RedstoneBlockCatalog.classify(blockId);
            boolean accepted = filter.matches(blockId, roles);
            if (knownStates.size() < MAX_CACHED_STATES) knownStates.put(state, accepted);
            return accepted;
        };
        LoadedBlockScanTask scan = LoadedBlockScanTask.nearestFirst(level, origin,
                horizontalRadius, verticalRadius, MAX_DISCOVERY_MATCHES, matches, (pos, state) -> {
                    if (!RedstoneScanBounds.contains(pos, origin, horizontalRadius, verticalRadius)) return;
                    RedstoneStateReader.read(level, pos).ifPresent(observation -> {
                        if (filter.matches(observation.blockId(), observation.roles())) {
                            RedstoneOverlayState overlay = RedstoneOverlayState.of(observation,
                                    RedstoneQuasiConnectivityDetector.isCandidate(level, observation));
                            // Do not let nearby invisible blocks exhaust the visible marker budget.
                            int priority = overlay == RedstoneOverlayState.HIDDEN ? 1 : 0;
                            results.put(observation, priority);
                        }
                    });
                });
        ScanTaskQueue.Handle handle = WorldScanScheduler.submit(level, scan);
        return new RedstoneScanJob(scan, handle, results);
    }

    /** Only results from the current client world are exposed. */
    public List<RedstoneBlockObservation> snapshot() {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread()) throw new IllegalStateException("Redstone scan results require the client thread");
        ClientLevel current = mc.level;
        if (scan.isCancelled() || current == null) return List.of();
        return results.snapshot(current, current.dimension().toString());
    }

    public boolean isComplete() {
        return scan.isFinished();
    }

    public boolean isCancelled() {
        return scan.isCancelled();
    }

    public boolean isActive() {
        return handle.isActive();
    }

    public int visitedSections() {
        return scan.visitedSections();
    }

    public int matchedBlocks() {
        return scan.matchesFound();
    }

    public void cancel() {
        if (!Minecraft.getInstance().isSameThread()) {
            throw new IllegalStateException("Redstone scan cancellation requires the client thread");
        }
        handle.cancel();
        results.invalidate();
    }
}
//#endif
