package ddstweak.core.world.observe;

//#if MC >= 12111
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class WatchRegistryTest {
    @Test
    void sharedPositionIsProbedOnceAndNotifiedOnlyOnChanges() {
        WatchRegistry<String, Integer> registry = new WatchRegistry<>();
        List<String> changes = new ArrayList<>();
        registry.watch("A", (key, previous, current) -> changes.add("first:" + current.value()));
        registry.watch("A", (key, previous, current) -> changes.add("second:" + current.value()));
        AtomicInteger probes = new AtomicInteger();

        registry.poll(8, 100, () -> 0, key -> {
            probes.incrementAndGet();
            return WatchRegistry.Snapshot.available(7);
        });
        registry.poll(8, 100, () -> 0, key -> {
            probes.incrementAndGet();
            return WatchRegistry.Snapshot.available(7);
        });

        assertEquals(2, probes.get());
        assertEquals(List.of("first:7", "second:7"), changes);
        registry.poll(8, 100, () -> 0, key -> WatchRegistry.Snapshot.available(8));
        assertEquals(List.of("first:7", "second:7", "first:8", "second:8"), changes);
    }

    @Test
    void unavailableThenAvailableIsObservableWithoutInventingAState() {
        WatchRegistry<Integer, String> registry = new WatchRegistry<>();
        List<WatchRegistry.Snapshot<String>> history = new ArrayList<>();
        registry.watch(123, (key, previous, current) -> history.add(current));
        registry.poll(1, 100, () -> 0, key -> WatchRegistry.Snapshot.unavailable());
        registry.poll(1, 100, () -> 0, key -> WatchRegistry.Snapshot.unavailable());
        registry.poll(1, 100, () -> 0, key -> WatchRegistry.Snapshot.available("powered"));
        assertEquals(List.of(WatchRegistry.Snapshot.unavailable(),
                WatchRegistry.Snapshot.available("powered")), history);
    }

    @Test
    void fairRotationRespectsSampleLimitAndDeadline() {
        WatchRegistry<String, Integer> registry = new WatchRegistry<>();
        registry.watch("A", (key, previous, current) -> {});
        registry.watch("B", (key, previous, current) -> {});
        registry.watch("C", (key, previous, current) -> {});
        List<String> sampled = new ArrayList<>();
        AtomicLong now = new AtomicLong();
        assertEquals(2, registry.poll(2, 100, now::get, key -> {
            sampled.add(key);
            return WatchRegistry.Snapshot.available(1);
        }));
        assertEquals(1, registry.poll(3, 100, now::get, key -> {
            sampled.add(key);
            now.set(100);
            return WatchRegistry.Snapshot.available(1);
        }));
        assertEquals(List.of("A", "B", "C"), sampled);
    }

    @Test
    void cancelLastWatcherRemovesPositionAndWorldResetInvalidatesHandles() {
        WatchRegistry<String, Integer> registry = new WatchRegistry<>();
        var first = registry.watch("A", (key, previous, current) -> {});
        var second = registry.watch("A", (key, previous, current) -> {});
        assertEquals(1, registry.watchedPositions());
        assertEquals(2, registry.subscriptionCount());
        first.close();
        first.close();
        assertEquals(1, registry.subscriptionCount());
        assertEquals(1, registry.watchedPositions());
        second.close();
        assertEquals(0, registry.watchedPositions());

        var stale = registry.watch("B", (key, previous, current) -> {});
        registry.clear();
        assertFalse(stale.isActive());
        stale.close();
        assertEquals(0, registry.subscriptionCount());
    }

    @Test
    void unregisterDuringCallbackDoesNotCorruptRotation() {
        WatchRegistry<Integer, Integer> registry = new WatchRegistry<>();
        AtomicReference<WatchRegistry<Integer, Integer>.Watch> handle = new AtomicReference<>();
        handle.set(registry.watch(1, (key, previous, current) -> handle.get().close()));
        registry.watch(2, (key, previous, current) -> {});
        assertEquals(2, registry.poll(2, 100, () -> 0,
                key -> WatchRegistry.Snapshot.available(key)));
        assertEquals(1, registry.watchedPositions());
        assertEquals(1, registry.subscriptionCount());
    }

    @Test
    void rejectsUnboundedSubscriptionsAndInvalidSnapshots() {
        WatchRegistry<Integer, Integer> registry = new WatchRegistry<>();
        for (int i = 0; i < WatchRegistry.MAX_SUBSCRIPTIONS; i++) {
            registry.watch(i, (key, previous, current) -> {});
        }
        assertThrows(IllegalStateException.class,
                () -> registry.watch(-1, (key, previous, current) -> {}));
        assertThrows(IllegalArgumentException.class,
                () -> registry.poll(-1, 0, () -> 0, k -> WatchRegistry.Snapshot.unavailable()));
        assertThrows(IllegalArgumentException.class,
                () -> new WatchRegistry.Snapshot<>(false, 1));
        assertThrows(NullPointerException.class,
                () -> WatchRegistry.Snapshot.available(null));
    }
}
//#endif
