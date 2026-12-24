package ddstweak.integration.dds.schematicinventory;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Full item totals from one bounded physical scan, independent of material targets.
 * 一次物理扫描的全物品汇总，不依赖投影所需物品。
 */
final class InventoryScopeStock {
    static final int MAX_ITEMS = 8192, MAX_TEXT = 24000;
    final String scope;
    final Map<String, Long> counts;
    final SchematicInventorySnapshot.Coverage coverage;
    final SchematicInventorySnapshot.Source source;
    final long observedSinceNanos, receivedNanos, refreshInterval;

    private InventoryScopeStock(InventoryQueryWire.Request request, Map<String, Long> counts,
                                SchematicInventorySnapshot snapshot) {
        scope = request.stockScope();
        this.counts = Map.copyOf(counts);
        coverage = snapshot.coverage;
        source = snapshot.source;
        observedSinceNanos = snapshot.observedSinceNanos;
        receivedNanos = snapshot.receivedNanos;
        refreshInterval = SchematicInventoryBatchScheduler.refreshInterval(snapshot);
    }

    static Map<String, Long> decode(String text) {
        if (text == null || text.length() > MAX_TEXT) throw new IllegalArgumentException("Invalid full stock size");
        Map<String, Long> items = new HashMap<>();
        if (text.isEmpty()) return items;
        for (String row : text.split(";", -1)) {
            String[] fields = row.split(",", -1);
            if (fields.length != 2 || fields[0].length() > 128
                    || !fields[0].matches("[a-z0-9._-]+:[a-z0-9/._-]+")
                    || !fields[1].matches("[0-9]{1,19}"))
                throw new IllegalArgumentException("Invalid full stock row");
            long count = Long.parseLong(fields[1]);
            if (count <= 0 || items.putIfAbsent(fields[0], count) != null || items.size() > MAX_ITEMS)
                throw new IllegalArgumentException("Invalid full stock count");
        }
        return items;
    }

    static InventoryScopeStock validated(SchematicInventorySnapshot snapshot, Map<String, Long> items) {
        if (items == null || snapshot.request.locate || snapshot.source != SchematicInventorySnapshot.Source.CDA)
            return null;
        for (int i = 0; i < snapshot.request.targets.size(); i++) {
            if (!snapshot.counts.get(i).equals(items.getOrDefault(snapshot.request.targets.get(i), 0L)))
                return null;
        }
        return new InventoryScopeStock(snapshot.request, items, snapshot);
    }

    static final class Accumulator {
        private Map<String, Long> counts = new HashMap<>();

        void add(Map<String, Long> container) {
            if (counts == null) return;
            try {
                for (var item : container.entrySet()) {
                    counts.merge(item.getKey(), item.getValue(), Math::addExact);
                    if (counts.size() > MAX_ITEMS) {
                        counts = null;
                        return;
                    }
                }
            } catch (ArithmeticException error) {
                counts = null;
            }
        }

        InventoryScopeStock finish(InventoryQueryWire.Request request, SchematicInventorySnapshot snapshot) {
            Objects.requireNonNull(snapshot);
            return counts == null ? null : new InventoryScopeStock(request, counts, snapshot);
        }
    }
}
