package ddstweak.integration.dds.schematicinventory;

import ddstweak.network.DdsClientNetwork;
import ddstweak.network.DdsClientSessionHooks;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;

/**
 * Connection-scoped material inventory query state; no SMS requests or inventory mutations.
 * 材料库存查询状态随连接隔离，不发送取材请求或修改真实库存。
 */
public final class InventoryQueryClient {
    public static final String REQUEST_C2S = "inventory_query_request_v2";
    public static final String RESULT_S2C = "inventory_query_result_v2";
    public static final String FULL_STOCK_S2C = "inventory_query_full_stock_v1";
    private static final long MIN_INTERVAL = 1_100_000_000L;
    private static final long TIMEOUT = 35_000_000_000L;
    private static final long NEARBY_TIMEOUT = 65_000_000_000L;

    public enum Status { UNAVAILABLE, PENDING, COMPLETE, PARTIAL, BUSY, INVALID, TIMEOUT }

    private static boolean initialized;
    private static int nextId, pendingId;
    private static long sentAt;
    private static InventoryQueryWire.Request pending;
    private static SchematicInventorySnapshot snapshot;
    private static Map<String, Long> pendingFullStock;
    private static InventoryScopeStock fullStock;
    private static Status status = Status.UNAVAILABLE;

    private InventoryQueryClient() {}

    public static void initialize() {
        if (initialized) return;
        DdsClientNetwork.registerC2S(REQUEST_C2S);
        DdsClientNetwork.registerS2CHandler(RESULT_S2C, InventoryQueryClient::receive);
        DdsClientNetwork.registerS2CHandler(FULL_STOCK_S2C, InventoryQueryClient::receiveFullStock);
        DdsClientSessionHooks.registerResetHook(InventoryQueryClient::reset);
        initialized = true;
    }

    public static boolean request(InventoryQueryWire.Request request) {
        if (!DdsClientNetwork.canSend(REQUEST_C2S)) {
            reset();
            return false;
        }
        if (request == null) {
            invalidate();
            return false;
        }
        if (pending != null && !pending.equals(request)) invalidate();
        if (snapshot != null && !snapshot.request.equals(request)) invalidate();
        long now = System.nanoTime();
        if (pending != null || sentAt != 0 && now - sentAt < MIN_INTERVAL) return false;
        if (nextId == Integer.MAX_VALUE) return false;
        int id = ++nextId;
        CompoundTag packet = new CompoundTag();
        packet.putInt("schema", InventoryQueryWire.SCHEMA);
        packet.putInt("request_id", id);
        packet.putString("regions", request.regions);
        packet.putString("scope", request.scope);
        packet.putString("items", request.items);
        packet.putInt("locate", request.locate ? 1 : 0);
        if (!DdsClientNetwork.send(REQUEST_C2S, packet)) return false;
        pending = request;
        pendingId = id;
        sentAt = now;
        snapshot = null;
        pendingFullStock = null;
        fullStock = null;
        status = Status.PENDING;
        return true;
    }

    private static void receiveFullStock(CompoundTag data) {
        if (pending == null || pending.locate || data.getIntOr("request_id", 0) != pendingId) return;
        pendingFullStock = null;
        if (data.size() != 3 || data.getIntOr("schema", 0) != 1) return;
        try {
            pendingFullStock = InventoryScopeStock.decode(data.getStringOr("items", "!"));
        } catch (IllegalArgumentException ignored) {
            // Optional data cannot invalidate the original v2 response.
            // 附加数据异常不影响原 v2 查询。
        }
    }

    private static void receive(CompoundTag data) {
        if (pending == null || data.getIntOr("request_id", 0) != pendingId) return;
        InventoryQueryWire.Request request = pending;
        Map<String, Long> supplemental = pendingFullStock;
        pendingFullStock = null;
        fullStock = null;
        pending = null;
        pendingId = 0;
        snapshot = null;
        if (data.size() != 6 || data.getIntOr("schema", 0) != InventoryQueryWire.SCHEMA) {
            status = Status.INVALID;
            return;
        }
        String result = data.getStringOr("status", "");
        if ("complete".equals(result) || "partial".equals(result)) {
            try {
                boolean complete = "complete".equals(result);
                List<Long> counts = InventoryQueryWire.decodeCounts(
                        data.getStringOr("counts", ""), request.targets.size());
                int truncated = data.getIntOr("locations_truncated", -1);
                if (truncated != 0 && truncated != 1) throw new IllegalArgumentException("Invalid location status");
                List<InventoryQueryWire.Location> locations = InventoryQueryWire.decodeLocations(
                        request, counts, data.getStringOr("locations", ""), truncated == 1);
                snapshot = new SchematicInventorySnapshot(request, SchematicInventorySnapshot.Source.CDA,
                        complete ? SchematicInventorySnapshot.Coverage.COMPLETE : SchematicInventorySnapshot.Coverage.PARTIAL,
                        counts, locations, truncated == 1, sentAt, System.nanoTime());
                fullStock = InventoryScopeStock.validated(snapshot, supplemental);
                status = complete ? Status.COMPLETE : Status.PARTIAL;
            } catch (IllegalArgumentException error) {
                status = Status.INVALID;
            }
            return;
        }
        switch (result) {
            case "busy": status = Status.BUSY; break;
            case "timeout": status = Status.TIMEOUT; break;
            case "unavailable": status = Status.UNAVAILABLE; break;
            default: status = Status.INVALID;
        }
    }

    public static void onClientTick() {
        if (!DdsClientNetwork.canSend(REQUEST_C2S)) {
            reset();
            return;
        }
        long now = System.nanoTime();
        long timeout = pending != null && pending.nearby ? NEARBY_TIMEOUT : TIMEOUT;
        if (pending != null && now - sentAt >= timeout) {
            invalidate();
            status = Status.TIMEOUT;
        }
        if (snapshot != null && !snapshot.isFresh(now)) invalidate();
    }

    public static SchematicInventorySnapshot snapshot(InventoryQueryWire.Request request) {
        if (!DdsClientNetwork.canSend(REQUEST_C2S)) return null;
        return snapshot != null && snapshot.request.equals(request)
                && snapshot.isFresh(System.nanoTime()) ? snapshot : null;
    }

    static InventoryScopeStock scopeStock(InventoryQueryWire.Request request) {
        return snapshot(request) != null ? fullStock : null;
    }

    public static Status status() { return status; }

    public static void invalidate() {
        pending = null;
        pendingId = 0;
        snapshot = null;
        pendingFullStock = null;
        fullStock = null;
        status = Status.UNAVAILABLE;
    }

    private static void reset() {
        invalidate();
        sentAt = 0;
    }
}
