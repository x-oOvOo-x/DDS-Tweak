package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import ddstweak.config.Configs;
import ddstweak.core.world.observe.BlockObservationService;
import ddstweak.core.world.observe.WatchRegistry;
import ddstweak.core.world.overlay.WorldOverlayManager;
import ddstweak.platform.minecraft.MinecraftCompat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Client-only opt-in live redstone overlay.
 *
 * Discovery uses the existing cooperative loaded-chunk scanner; active results
 * use the shared sampled BlockObservationService, not new per-block tick hooks.
 * Rapid pulses may be missed by polling and never prove a server tick/BUD event.
 */
public final class RedstoneInspectorFeature {
    private static final Logger LOGGER = LoggerFactory.getLogger(RedstoneInspectorFeature.class);
    private static final int RESCAN_INTERVAL_TICKS = 100;
    private static final int MOVEMENT_RESCAN_DISTANCE = 12;
    private static final int MAX_QC_CHECKS_PER_TICK = 64;
    private static final long QC_REFRESH_BUDGET_NANOS = 500_000L;
    private static final Map<BlockPos, RedstoneBlockObservation> OBSERVATIONS = new LinkedHashMap<>();
    private static final Map<BlockPos, RedstoneOverlayState> OVERLAY_STATES = new LinkedHashMap<>();
    private static final Map<BlockPos, WatchRegistry<BlockPos, BlockState>.Watch> WATCHES = new LinkedHashMap<>();
    private static final RedstoneOverlayRefreshQueue QC_REFRESH_QUEUE = new RedstoneOverlayRefreshQueue();
    private static final RedstoneVisibleSnapshotCache VISIBLE_SNAPSHOTS = new RedstoneVisibleSnapshotCache();
    private static long visibleRevision;

    private static ClientLevel activeLevel;
    private static RedstoneScanJob scan;
    private static ScanSettings lastSettings;
    private static BlockPos scanOrigin;
    private static long ticks;
    private static long nextScanTick;
    private static boolean initialized;
    private static boolean reportManualScan;
    private static RedstoneScanFilter activeFilter;

    private RedstoneInspectorFeature() {}

    public static void initialize() {
        if (initialized) return;
        initialized = true;
        ClientTickEvents.END_CLIENT_TICK.register(RedstoneInspectorFeature::tick);
        WorldOverlayManager.registerLayer("ddstweak:redstone_inspector", 200, RedstoneInspectorRenderer::render);
        Configs.Visual.REDSTONE_INSPECTOR.getKeybind().setCallback((action, key) -> {
            Configs.Visual.REDSTONE_INSPECTOR.toggleBooleanValue();
            if (!Configs.Visual.REDSTONE_INSPECTOR.getBooleanValue()) clear();
            return true;
        });
    }

    private static void tick(Minecraft mc) {
        if (!enabled() || mc.level == null || mc.player == null) {
            clear();
            return;
        }
        if (activeLevel != mc.level) {
            clear();
            activeLevel = mc.level;
        }

        ticks++;
        ScanSettings settings = currentSettings();
        activeFilter = settings.filter();
        BlockPos playerPos = mc.player.blockPosition();
        if (!settings.equals(lastSettings)
                || scanOrigin != null && scanOrigin.distManhattan(playerPos) > MOVEMENT_RESCAN_DISTANCE) {
            if (scan != null) scan.cancel();
            scan = null;
            nextScanTick = 0;
        }

        if (scan != null && !scan.isActive()) {
            if (scan.isComplete() && !scan.isCancelled()) {
                List<RedstoneBlockObservation> selected = scan.snapshot();
                installWatches(mc.level, selected, true);
                if (reportManualScan) {
                    LOGGER.info("Redstone Inspector scan: sections={}, matched={}, selected={}, watched={}",
                            scan.visitedSections(), scan.matchedBlocks(), selected.size(), WATCHES.size());
                }
            } else if (reportManualScan) {
                LOGGER.warn("Redstone Inspector manual scan did not complete");
            }
            reportManualScan = false;
            scan = null;
            nextScanTick = ticks + RESCAN_INTERVAL_TICKS;
        }

        if (scan == null && ticks >= nextScanTick) {
            try {
                scan = RedstoneScanJob.start(mc.level, playerPos,
                        settings.range(), Math.min(32, settings.range()),
                        settings.maxResults(), settings.filter());
                scanOrigin = playerPos.immutable();
                lastSettings = settings;
            } catch (IllegalStateException error) {
                LOGGER.warn("Redstone scan could not be queued: {}", error.getMessage());
                scanOrigin = playerPos.immutable();
                lastSettings = settings;
                nextScanTick = ticks + RESCAN_INTERVAL_TICKS;
            }
        }
        // Append partial results without discarding the previous complete scan.
        // This also allows progressive discovery in multiplayer worlds.
        if (scan != null && scan.isActive() && ticks % 5 == 0) {
            installWatches(mc.level, scan.snapshot(), false);
        }
        refreshOverlayStates(mc.level);
    }

    /** Queue a new loaded-chunk discovery without discarding the last visible snapshot. */
    public static boolean requestRescan() {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread() || !enabled() || mc.level == null || mc.player == null) return false;
        if (scan != null) scan.cancel();
        scan = null;
        scanOrigin = null;
        nextScanTick = 0;
        reportManualScan = true;
        return true;
    }

    private static boolean enabled() {
        return Configs.Visual.REDSTONE_INSPECTOR.getBooleanValue();
    }

    private static ScanSettings currentSettings() {
        RedstoneScanViewMode mode = Configs.Visual.REDSTONE_INSPECTOR_VIEW.getOptionListValue()
                instanceof RedstoneScanViewMode selected ? selected : RedstoneScanViewMode.ALL;
        RedstoneScanFilter filter = new RedstoneScanFilter(mode.roles(),
                validIds(Configs.Visual.REDSTONE_INSPECTOR_INCLUDE.getStrings(), true),
                validIds(Configs.Visual.REDSTONE_INSPECTOR_EXCLUDE.getStrings(), false));
        return new ScanSettings(Configs.Visual.REDSTONE_INSPECTOR_RANGE.getIntegerValue(),
                Configs.Visual.REDSTONE_INSPECTOR_MAX_MARKERS.getIntegerValue(), filter);
    }

    private static Set<String> validIds(List<String> input, boolean include) {
        Set<String> result = new LinkedHashSet<>();
        for (String id : input) {
            if (id == null || id.isBlank()) continue;
            String normalized = id.trim().toLowerCase(Locale.ROOT);
            int separator = normalized.indexOf(':');
            if (separator > 0 && separator < normalized.length() - 1) {
                result.add(normalized);
            } else if (include) {
                // An invalid include entry must not broaden the filter into "include all".
                result.add("ddstweak:invalid_include_entry");
            }
        }
        return Set.copyOf(result);
    }

    private static void installWatches(ClientLevel level, List<RedstoneBlockObservation> snapshot,
                                       boolean completed) {
        // In-progress results are incomplete by definition. Removing old positions
        // here caused the observed periodic overlay blinking during rescans.
        if (completed) {
            Set<BlockPos> selected = new LinkedHashSet<>();
            for (RedstoneBlockObservation observation : snapshot) selected.add(observation.position());
            var watchIterator = WATCHES.entrySet().iterator();
            while (watchIterator.hasNext()) {
                var entry = watchIterator.next();
                if (selected.contains(entry.getKey())) continue;
                watchIterator.remove();
                entry.getValue().close();
                removeObservation(entry.getKey());
            }
        }
        for (RedstoneBlockObservation observation : snapshot) {
            BlockPos position = observation.position();
            if (WATCHES.containsKey(position)) continue;
            try {
                WatchRegistry<BlockPos, BlockState>.Watch watch = BlockObservationService.watch(
                        level, position, (pos, previous, current) -> {
                            if (activeLevel != level || !enabled()) return;
                            if (!current.available()) {
                                removeObservation(pos);
                                return;
                            }
                            // Refresh the current client BlockState regardless of the filter
                            // captured at registration. Visibility uses the active filter; a completed
                            // replacement scan reconciles subscriptions to its filtered result set.
                            RedstoneStateReader.read(level, pos).ifPresentOrElse(
                                    updated -> updateObservation(pos, updated),
                                    () -> removeObservation(pos));
                        });
                WATCHES.put(position, watch);
                updateObservation(position, observation);
            } catch (IllegalStateException limitReached) {
                LOGGER.warn("Redstone watcher capacity reached: {}", limitReached.getMessage());
                break;
            }
        }
    }

    private static void clearWatches() {
        for (WatchRegistry<BlockPos, BlockState>.Watch watch : WATCHES.values()) watch.close();
        WATCHES.clear();
        OBSERVATIONS.clear();
        OVERLAY_STATES.clear();
        QC_REFRESH_QUEUE.clear();
        VISIBLE_SNAPSHOTS.clear();
        visibleRevision++;
    }

    private static void updateObservation(BlockPos position, RedstoneBlockObservation observation) {
        RedstoneBlockObservation previous = OBSERVATIONS.put(position, observation);
        if (!observation.equals(previous)) visibleRevision++;
        updateOverlayState(position, RedstoneOverlayState.of(observation, false));
        if (needsQcRefresh(observation)) QC_REFRESH_QUEUE.add(position);
        else QC_REFRESH_QUEUE.remove(position);
    }

    private static void removeObservation(BlockPos position) {
        if (OBSERVATIONS.remove(position) != null) visibleRevision++;
        if (OVERLAY_STATES.remove(position) != null) visibleRevision++;
        QC_REFRESH_QUEUE.remove(position);
    }

    private static boolean needsQcRefresh(RedstoneBlockObservation observation) {
        if (!RedstoneBlockCatalog.isQuasiConnectivityBlock(observation.blockId())) return false;
        RedstoneObservedStatus status = RedstoneObservedStatus.of(observation);
        return status == RedstoneObservedStatus.RETRACTED
                || status == RedstoneObservedStatus.NOT_TRIGGERED;
    }

    private static void updateOverlayState(BlockPos position, RedstoneOverlayState state) {
        if (state == RedstoneOverlayState.HIDDEN) {
            if (OVERLAY_STATES.remove(position) != null) visibleRevision++;
        } else if (OVERLAY_STATES.put(position, state) != state) {
            visibleRevision++;
        }
    }

    private static void refreshOverlayStates(ClientLevel level) {
        long deadline = System.nanoTime() + QC_REFRESH_BUDGET_NANOS;
        for (int checked = 0; checked < MAX_QC_CHECKS_PER_TICK
                && System.nanoTime() < deadline; checked++) {
            BlockPos position = QC_REFRESH_QUEUE.next();
            if (position == null) break;
            RedstoneBlockObservation observation = OBSERVATIONS.get(position);
            if (observation == null || !needsQcRefresh(observation)) {
                QC_REFRESH_QUEUE.remove(position);
                continue;
            }
            boolean qcCandidate = RedstoneQuasiConnectivityDetector.isCandidate(level, observation);
            updateOverlayState(position, RedstoneOverlayState.of(observation, qcCandidate));
        }
    }

    private static void clear() {
        if (scan != null) scan.cancel();
        scan = null;
        clearWatches();
        activeLevel = null;
        lastSettings = null;
        scanOrigin = null;
        nextScanTick = 0;
        reportManualScan = false;
        activeFilter = null;
    }

    /** Only returns results from the current active client world. */
    public static List<RedstoneBlockObservation> visible() {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled() || mc.level == null || mc.player == null || mc.level != activeLevel) return List.of();
        int horizontalRadius = Configs.Visual.REDSTONE_INSPECTOR_RANGE.getIntegerValue();
        int verticalRadius = Math.min(32, horizontalRadius);
        BlockPos origin = mc.player.blockPosition();
        return VISIBLE_SNAPSHOTS.snapshot(OBSERVATIONS, OVERLAY_STATES, origin,
                horizontalRadius, verticalRadius, activeFilter, visibleRevision);
    }

    public static RedstoneOverlayState overlayState(BlockPos position) {
        return OVERLAY_STATES.getOrDefault(position, RedstoneOverlayState.HIDDEN);
    }

    /** Explicit inspection action, not a constantly overwriting action-bar HUD. */
    public static boolean inspectTarget() {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled() || mc.level == null || mc.player == null || MinecraftCompat.screen(mc) != null
                || !(mc.hitResult instanceof BlockHitResult hit)) return false;
        var observation = RedstoneStateReader.read(mc.level, hit.getBlockPos());
        if (observation.isEmpty()) {
            MinecraftCompat.overlayMessage(mc,
                    Component.translatable("dds-tweak.redstone_inspector.no_state"));
            return true;
        }
        RedstoneBlockObservation state = observation.get();
        RedstoneObservedStatus status = RedstoneObservedStatus.of(state);
        RedstoneOverlayState overlay = RedstoneOverlayState.of(state,
                RedstoneQuasiConnectivityDetector.isCandidate(mc.level, state));
        String statusKey = overlay == RedstoneOverlayState.BUD_CANDIDATE
                ? "bud_candidate" : status.name().toLowerCase(Locale.ROOT);
        Component label = Component.translatable("dds-tweak.redstone_inspector.status." + statusKey);
        String power = state.signalStrength() == null ? "-" : state.signalStrength().toString();
        MinecraftCompat.overlayMessage(mc, Component.translatable(
                "dds-tweak.redstone_inspector.inspect", state.blockId(), label, power));
        return true;
    }

    private record ScanSettings(int range, int maxResults, RedstoneScanFilter filter) {}
}
//#endif
