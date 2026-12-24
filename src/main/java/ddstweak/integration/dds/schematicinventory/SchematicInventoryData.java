package ddstweak.integration.dds.schematicinventory;

import ddstweak.network.DdsClientSessionHooks;
import ddstweak.config.Configs;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import java.util.List;
import java.util.Map;
import ddstweak.network.DdsClientNetwork;

/**
 * Client demand boundary for CDA, integrated-server and Litematica query sources.
 * Historical physical observations remain a separate, non-confirming fallback.
 * 统一查询入口；CDA、单人内置服务端与 Litematica 查询共用快照，历史观测单独降级展示。
 */
public final class SchematicInventoryData {
    private static final InventoryObservationIndex OBSERVATIONS = new InventoryObservationIndex();
    private static boolean initialized;
    private static long historicalRevision = -1;
    private static long lastHistoricalRefreshNanos;
    private static InventoryQueryWire.Request activeRequest;
    private static SchematicInventorySnapshot historical;
    private static InventoryQueryWire.Request historicalRequest;
    private static Object demandLevel, demandConnection;
    private static boolean demandCdaAvailable, demandIntegrated;
    private static final SchematicInventoryBatchScheduler BATCHES =
            new SchematicInventoryBatchScheduler(new SchematicInventoryBatchScheduler.Provider() {
                @Override public void refresh(InventoryQueryWire.Request request) {
                    SchematicInventoryData.refresh(request);
                }
                @Override public SchematicInventorySnapshot snapshot(InventoryQueryWire.Request request) {
                    return SchematicInventoryData.snapshot(request);
                }
                @Override public InventoryScopeStock scopeStock(InventoryQueryWire.Request request) {
                    InventoryScopeStock server = InventoryQueryClient.scopeStock(request);
                    if (server != null) return server;
                    InventoryScopeStock integrated = IntegratedServerInventoryScanner.scopeStock(request);
                    return integrated != null ? integrated : LitematicaInventoryQueryProvider.scopeStock(request);
                }
                @Override public boolean failed(InventoryQueryWire.Request request) {
                    return queryFailed(request);
                }
                @Override public boolean locationRejected(InventoryQueryWire.Request request) {
                    return request.equals(activeRequest) && InventoryQueryClient.status() == InventoryQueryClient.Status.INVALID;
                }
                @Override public void stop() { stopProvider(); }
            });

    // The local server can scan bound stock and nearby locations independently.
    // 单人内置服务端的定位扫描不再阻塞绑定库存续期。
    private static final SchematicInventoryBatchScheduler LOCAL_LOCATIONS =
            new SchematicInventoryBatchScheduler(new SchematicInventoryBatchScheduler.Provider() {
                @Override public void refresh(InventoryQueryWire.Request request) {
                    IntegratedServerInventoryScanner.request(Minecraft.getInstance(), request);
                }
                @Override public SchematicInventorySnapshot snapshot(InventoryQueryWire.Request request) {
                    return IntegratedServerInventoryScanner.snapshot(request);
                }
                @Override public boolean failed(InventoryQueryWire.Request request) { return false; }
                @Override public void stop() { IntegratedServerInventoryScanner.reset(true); }
            });

    private SchematicInventoryData() {}

    public static boolean enabled() {
        //#if MC >= 12111
        return Configs.Tweaks.SCHEMATIC_INVENTORY_ENABLED.getBooleanValue()
                && ddstweak.feature.litematicareplace.runtime.LitematicaReplaceAvailability.isSupported();
        //#else
        //$$ return false;
        //#endif
    }

    public static void initialize() {
        if (initialized) return;
        // Losing the optional CDA protocol must not clear ordinary client observations.
        // CDA 协议失效不等于退出服务器；被动缓存只随完整连接清理。
        DdsClientSessionHooks.registerConnectionResetHook(SchematicInventoryData::reset);
        DdsClientSessionHooks.registerResetHook(SchematicInventoryData::clearMaterialDemand);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> reset());
        initialized = true;
    }

    public static void observe(String dimension, int x, int y, int z,
                               Map<String, Long> counts, long observedAt) {
        observe(dimension, x, y, z, counts, SchematicInventorySnapshot.Source.PASSIVE_CACHE, observedAt);
    }

    public static void observe(String dimension, int x, int y, int z,
                               Map<String, Long> counts, SchematicInventorySnapshot.Source source,
                               long observedAt) {
        OBSERVATIONS.observe(dimension, x, y, z, counts, source, observedAt);
    }

    public static void forget(String dimension, int x, int y, int z) {
        OBSERVATIONS.forget(dimension, x, y, z);
    }

    /**
     * Material-list demand is bound to the actual client world and connection.
     * 材料列表查询与真实世界和连接绑定，切换后不消费旧批次。
     */
    public static void setMaterialDemand(Minecraft mc, List<InventoryQueryWire.Request> requests) {
        if (mc == null || mc.level == null || mc.player == null || mc.getConnection() == null
                || requests.isEmpty() || !enabled()) {
            clearMaterialDemand();
            return;
        }
        boolean integrated = mc.getSingleplayerServer() != null;
        boolean cda = !integrated && DdsClientNetwork.canSend(InventoryQueryClient.REQUEST_C2S);
        if (demandLevel != mc.level || demandConnection != mc.getConnection() || demandCdaAvailable != cda
                || demandIntegrated != integrated) {
            clearMaterialDemand();
            demandLevel = mc.level;
            demandConnection = mc.getConnection();
            demandCdaAvailable = cda;
            demandIntegrated = integrated;
        }
        BATCHES.setDemand(demandLevel, integrated ? requests.stream().filter(request -> !request.locate).toList() : requests);
        if (integrated)
            LOCAL_LOCATIONS.setDemand(demandLevel, requests.stream().filter(request -> request.locate).toList());
    }

    public static SchematicInventoryMaterialCount materialCount(Minecraft mc, String item, int nativeAvailable) {
        long now = System.nanoTime();
        if (!validMaterialDemand(mc))
            return SchematicInventoryMaterialCount.from(nativeAvailable, item, null, null, now);
        return BATCHES.material(item, nativeAvailable, now);
    }

    static SchematicInventoryMaterialCount materialCount(Minecraft mc, InventoryQueryWire.Request scope,
                                                           String item, int nativeAvailable) {
        long now = System.nanoTime();
        if (!validMaterialDemand(mc))
            return SchematicInventoryMaterialCount.from(nativeAvailable, item, null, null, now);
        return BATCHES.material(scope, item, nativeAvailable, now);
    }

    public static List<SchematicInventorySnapshot> locations(Minecraft mc) {
        return validMaterialDemand(mc) ? (demandIntegrated ? LOCAL_LOCATIONS : BATCHES).locations(System.nanoTime()) : List.of();
    }

    static boolean disprovesLocation(InventoryQueryWire.Location location, java.util.Set<String> targets,
                                      SchematicInventorySnapshot snapshot) {
        return OBSERVATIONS.disprovesLocation(location.dimension, location.x, location.y, location.z,
                targets, snapshot.observedSinceNanos);
    }

    public static boolean requestMaterialRefresh(Minecraft mc) {
        if (!validMaterialDemand(mc)) return false;
        long now = System.nanoTime();
        boolean stock = BATCHES.requestRefresh(now);
        boolean nearby = demandIntegrated && LOCAL_LOCATIONS.requestRefresh(now);
        return stock || nearby;
    }

    public static void pauseMaterialDemand() {
        BATCHES.pause();
        LOCAL_LOCATIONS.pause();
    }

    public static void clearMaterialDemand() {
        BATCHES.clear();
        LOCAL_LOCATIONS.clear();
        demandLevel = null;
        demandConnection = null;
    }

    static boolean validMaterialDemand(Minecraft mc) {
        return demandLevel != null && mc != null && mc.player != null
                && mc.level == demandLevel && mc.getConnection() == demandConnection
                && enabled()
                && demandIntegrated == (mc.getSingleplayerServer() != null)
                && (demandIntegrated || demandCdaAvailable == DdsClientNetwork.canSend(InventoryQueryClient.REQUEST_C2S));
    }

    private static boolean queryFailed(InventoryQueryWire.Request request) {
        if (!request.equals(activeRequest)) return true;
        InventoryQueryClient.Status status = InventoryQueryClient.status();
        return status == InventoryQueryClient.Status.INVALID || status == InventoryQueryClient.Status.BUSY
                || LitematicaInventoryQueryProvider.failed(request);
    }

    /** Explicit client-thread demand. Does not run when there is no active feature request. */
    public static void refresh(InventoryQueryWire.Request request) {
        if (request == null || !enabled()) {
            stop();
            return;
        }

        activeRequest = request;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null) {
            LitematicaInventoryQueryProvider.stop();
            IntegratedServerInventoryScanner.request(mc, request);
            refreshHistorical(request);
            return;
        }

        if (InventoryQueryClient.snapshot(request) != null) {
            LitematicaInventoryQueryProvider.stop();
            refreshHistorical(request);
            return;
        }
        refreshHistorical(request);
        InventoryQueryClient.Status status = InventoryQueryClient.status();
        if (status == InventoryQueryClient.Status.PENDING
                || status == InventoryQueryClient.Status.BUSY
                || status == InventoryQueryClient.Status.INVALID) {
            LitematicaInventoryQueryProvider.stop();
            return;
        }
        if (LitematicaInventoryQueryProvider.owns(request)) return;

        if (ddstweak.network.DdsClientNetwork.canSend(InventoryQueryClient.REQUEST_C2S)) {
            InventoryQueryClient.request(request);
            status = InventoryQueryClient.status();
            if (status == InventoryQueryClient.Status.PENDING
                    || status == InventoryQueryClient.Status.BUSY
                    || status == InventoryQueryClient.Status.INVALID) {
                LitematicaInventoryQueryProvider.stop();
                return;
            }
        }
        LitematicaInventoryQueryProvider.request(mc, request);
    }

    /** Cache-only read for the eventual material-list/HUD/highlight consumers. */
    public static SchematicInventorySnapshot snapshot(InventoryQueryWire.Request request) {
        if (request == null || !enabled()) return null;
        SchematicInventorySnapshot server = InventoryQueryClient.snapshot(request);
        if (server != null) return server;
        SchematicInventorySnapshot integrated = IntegratedServerInventoryScanner.snapshot(request);
        if (integrated != null) return integrated;
        SchematicInventorySnapshot litematica = LitematicaInventoryQueryProvider.snapshot(request);
        if (litematica != null) return litematica;
        return historical != null && historical.request.equals(request)
                && historicalRevision == OBSERVATIONS.revision() ? historical : null;
    }

    public static void onClientTick(Minecraft mc) {
        //#if MC >= 12111
        if (ddstweak.feature.litematicareplace.runtime.LitematicaReplaceAvailability.isSupported())
            SchematicInventoryMaterialListClient.tick(mc);
        //#endif
        // Singleplayer history is loaded/saved independently of whether the feature is enabled.
        // 单人历史缓存的生命周期独立于功能开关，关闭功能不会丢弃已保存记录。
        if (SchematicInventoryPersistence.tick(mc, OBSERVATIONS)) {
            historical = null;
            historicalRevision = -1;
        }
        if (!enabled()) {
            stop();
            return;
        }
        if (demandLevel != null && !validMaterialDemand(mc)) clearMaterialDemand();
        InventoryQueryClient.Status status = InventoryQueryClient.status();
        if (activeRequest != null && mc.getSingleplayerServer() == null) {
            if (InventoryQueryClient.snapshot(activeRequest) != null
                    || status == InventoryQueryClient.Status.PENDING
                    || status == InventoryQueryClient.Status.BUSY
                    || status == InventoryQueryClient.Status.INVALID) {
                LitematicaInventoryQueryProvider.stop();
            } else if (!ddstweak.network.DdsClientNetwork.canSend(InventoryQueryClient.REQUEST_C2S)
                    || status == InventoryQueryClient.Status.UNAVAILABLE
                    || status == InventoryQueryClient.Status.TIMEOUT) {
                LitematicaInventoryQueryProvider.request(mc, activeRequest);
            }
        }
        //#if MC >= 12111
        SchematicInventoryMenuObservation.tick(mc);
        //#endif
        IntegratedServerInventoryScanner.tick(mc);
        LitematicaInventoryQueryProvider.tick(mc);

        long now = System.nanoTime();
        if (activeRequest != null && historicalRevision != OBSERVATIONS.revision()
                && now - lastHistoricalRefreshNanos >= 500_000_000L)
            refreshHistorical(activeRequest);
        if (demandLevel != null) {
            BATCHES.tick(now);
            if (demandIntegrated) LOCAL_LOCATIONS.tick(now);
        }
    }

    public static void stop() {
        //#if MC >= 12111
        SchematicInventoryMenuObservation.stop();
        //#endif
        clearMaterialDemand();
        stopProvider();
        IntegratedServerInventoryScanner.reset();
    }

    private static void stopProvider() {
        IntegratedServerInventoryScanner.reset(false);
        LitematicaInventoryQueryProvider.stop();
        InventoryQueryClient.invalidate();
        historical = null;
        historicalRequest = null;
        historicalRevision = -1;
        lastHistoricalRefreshNanos = 0;
        activeRequest = null;
    }

    private static void refreshHistorical(InventoryQueryWire.Request request) {
        if (!request.equals(historicalRequest) || historicalRevision != OBSERVATIONS.revision()) {
            synchronized (OBSERVATIONS) {
                long now = System.nanoTime();
                historical = OBSERVATIONS.historical(request, now);
                historicalRequest = request;
                historicalRevision = OBSERVATIONS.revision();
                lastHistoricalRefreshNanos = now;
            }
        }
    }

    private static void reset() {
        stop();
        SchematicInventoryBindingClient.reset();
        LitematicaInventoryQueryProvider.reset();
        SchematicInventoryPersistence.detach(OBSERVATIONS);
        OBSERVATIONS.clear();
    }
}
