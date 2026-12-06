package ddstweak.core.world.observe;

//#if MC >= 12111
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Bounded round-robin observation of explicitly watched keys.
 * No world data is fetched until poll() is called on the client thread.
 */
public final class WatchRegistry<K, V> {
    public static final int MAX_SUBSCRIPTIONS = 512;

    public record Snapshot<V>(boolean available, V value) {
        public Snapshot {
            if (available != (value != null)) {
                throw new IllegalArgumentException("An available snapshot requires a non-null value");
            }
        }

        public static <V> Snapshot<V> available(V value) {
            return new Snapshot<>(true, Objects.requireNonNull(value));
        }

        public static <V> Snapshot<V> unavailable() {
            return new Snapshot<>(false, null);
        }
    }

    @FunctionalInterface
    public interface Listener<K, V> {
        /** Previous is null for the first observation of a key. */
        void changed(K key, Snapshot<V> previous, Snapshot<V> current);
    }

    private final Map<K, Entry> entries = new LinkedHashMap<>();
    private final Deque<K> rotation = new ArrayDeque<>();
    private int subscriptions;

    public Watch watch(K key, Listener<K, V> listener) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(listener, "listener");
        if (subscriptions >= MAX_SUBSCRIPTIONS) {
            throw new IllegalStateException("World observation subscription limit reached");
        }
        Entry entry = entries.get(key);
        if (entry == null) {
            entry = new Entry();
            entries.put(key, entry);
            rotation.addLast(key);
        }
        Watch watch = new Watch(key, listener);
        entry.watchers.add(watch);
        subscriptions++;
        return watch;
    }

    /**
     * At most one sample per watched key per call; slow or unavailable keys
     * cannot starve others. The caller supplies a shared monotonic deadline.
     */
    public int poll(int maxSamples, long deadlineNanos, LongSupplier clock,
                    Function<K, Snapshot<V>> sampler) {
        if (maxSamples < 0) throw new IllegalArgumentException("maxSamples must be non-negative");
        Objects.requireNonNull(clock);
        Objects.requireNonNull(sampler);
        int remaining = Math.min(maxSamples, rotation.size());
        int sampled = 0;
        while (remaining-- > 0 && !rotation.isEmpty() && clock.getAsLong() < deadlineNanos) {
            K key = rotation.removeFirst();
            Entry entry = entries.get(key);
            if (entry == null) continue;
            rotation.addLast(key);

            Snapshot<V> next = Objects.requireNonNull(sampler.apply(key));
            Snapshot<V> previous = entry.last;
            if (!next.equals(previous)) {
                entry.last = next;
                for (Watch watch : new ArrayList<>(entry.watchers)) {
                    if (watch.active) watch.listener.changed(key, previous, next);
                }
            }
            sampled++;
        }
        return sampled;
    }

    /** Invalidate observations without reporting stale values in the next world. */
    public void clear() {
        for (Entry entry : entries.values()) {
            for (Watch watch : entry.watchers) watch.active = false;
        }
        entries.clear();
        rotation.clear();
        subscriptions = 0;
    }

    public int watchedPositions() {
        return entries.size();
    }

    public int subscriptionCount() {
        return subscriptions;
    }

    private final class Entry {
        final List<Watch> watchers = new ArrayList<>();
        Snapshot<V> last;
    }

    public final class Watch implements AutoCloseable {
        private final K key;
        private final Listener<K, V> listener;
        private boolean active = true;

        private Watch(K key, Listener<K, V> listener) {
            this.key = key;
            this.listener = listener;
        }

        public boolean isActive() {
            return active;
        }

        @Override
        public void close() {
            if (!active) return;
            active = false;
            subscriptions--;
            Entry entry = entries.get(key);
            if (entry == null) return;
            entry.watchers.remove(this);
            if (entry.watchers.isEmpty()) {
                entries.remove(key);
                rotation.remove(key);
            }
        }
    }
}
//#endif
