package ddstweak.integration.dds.schematicinventory;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded session cache shared by placements with identical selected warehouse geometry.
 * 按仓库选区几何共享会话缓存，不按投影或批次划分。
 */
final class InventoryStockCache {
    private static final int MAX_SCOPES = 8, MAX_TARGETS_PER_SCOPE = 8192;
    private static final long MAX_AGE = 30L * 60 * 1_000_000_000L;
    private record Item(long count, SchematicInventorySnapshot.Coverage coverage, long observedSince, long received) {}
    private static final class Stock {
        final Map<String, Item> items = new LinkedHashMap<>(16, .75f, true);
        InventoryScopeStock full;
    }
    private final Map<String, Stock> scopes = new LinkedHashMap<>(16, .75f, true);

    private Stock getOrCreate(String scope) {
        Stock stock = scopes.computeIfAbsent(scope, key -> new Stock());
        while (scopes.size() > MAX_SCOPES) scopes.remove(scopes.keySet().iterator().next());
        return stock;
    }

    void record(SchematicInventorySnapshot snapshot) {
        Stock stock = getOrCreate(snapshot.request.stockScope());
        for (int i = 0; i < snapshot.request.targets.size(); i++) {
            String id = snapshot.request.targets.get(i);
            Item previous = stock.items.get(id);
            boolean historical = snapshot.coverage == SchematicInventorySnapshot.Coverage.HISTORICAL;
            if (previous != null && (snapshot.receivedNanos - previous.received < 0
                    || historical && previous.coverage != SchematicInventorySnapshot.Coverage.HISTORICAL)) continue;
            stock.items.put(id, new Item(snapshot.counts.get(i), snapshot.coverage, snapshot.observedSinceNanos, snapshot.receivedNanos));
        }
        while (stock.items.size() > MAX_TARGETS_PER_SCOPE)
            stock.items.remove(stock.items.keySet().iterator().next());
    }

    void record(InventoryScopeStock value) {
        Stock stock = getOrCreate(value.scope);
        if (stock.full == null || value.receivedNanos - stock.full.receivedNanos >= 0) stock.full = value;
    }

    InventoryScopeStock full(InventoryQueryWire.Request request, long now) {
        Stock stock = scopes.get(request.stockScope());
        InventoryScopeStock full = stock == null ? null : stock.full;
        return full != null && validAge(full.receivedNanos, now) ? full : null;
    }

    SchematicInventoryMaterialCount material(InventoryQueryWire.Request request, String item,
                                              int nativeAvailable, long now) {
        if (request != null) {
            Stock stock = scopes.get(request.stockScope());
            if (stock != null) {
                Item value = stock.items.get(item);
                if (value != null && !validAge(value.received, now)) value = null;
                InventoryScopeStock full = full(request, now);
                if (full != null && (value == null
                        || value.coverage == SchematicInventorySnapshot.Coverage.HISTORICAL
                        || full.receivedNanos - value.received >= 0)) {
                    return SchematicInventoryMaterialCount.fromObservation(nativeAvailable,
                            full.counts.getOrDefault(item, 0L), full.coverage, full.observedSinceNanos, full.receivedNanos, now);
                }
                if (value != null)
                    return SchematicInventoryMaterialCount.fromObservation(nativeAvailable,
                            value.count, value.coverage, value.observedSince, value.received, now);
            }
        }
        return SchematicInventoryMaterialCount.from(nativeAvailable, item, null, null, now);
    }

    private static boolean validAge(long received, long now) {
        long age = now - received;
        return age >= 0 && age <= MAX_AGE;
    }

    void clear() { scopes.clear(); }
}
