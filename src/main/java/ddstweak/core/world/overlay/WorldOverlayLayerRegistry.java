package ddstweak.core.world.overlay;

//#if MC >= 12111
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Client-thread registry for ordered world-overlay render layers.
 * A layer owns its rendering pipeline; this registry only controls lifecycle and order.
 */
public final class WorldOverlayLayerRegistry {
    public static final int MAX_LAYERS = 64;

    @FunctionalInterface
    public interface Layer {
        void render();
    }

    private final Map<String, Registration> registrations = new LinkedHashMap<>();
    private long nextSequence;

    public Registration register(String id, int order, Layer layer) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(layer, "layer");
        if (id.isBlank()) throw new IllegalArgumentException("Layer id must not be blank");
        if (registrations.containsKey(id)) {
            throw new IllegalStateException("World overlay layer already registered: " + id);
        }
        if (registrations.size() >= MAX_LAYERS) {
            throw new IllegalStateException("World overlay layer limit reached");
        }
        Registration registration = new Registration(id, order, nextSequence++, layer);
        registrations.put(id, registration);
        return registration;
    }

    /** Returns an immutable render-order snapshot; registration changes affect the next frame. */
    public List<Registration> orderedLayers() {
        List<Registration> result = new ArrayList<>(registrations.values());
        result.sort(Comparator.comparingInt(Registration::order)
                .thenComparingLong(Registration::sequence));
        return List.copyOf(result);
    }

    public int size() {
        return registrations.size();
    }

    public final class Registration implements AutoCloseable {
        private final String id;
        private final int order;
        private final long sequence;
        private final Layer layer;
        private boolean active = true;

        private Registration(String id, int order, long sequence, Layer layer) {
            this.id = id;
            this.order = order;
            this.sequence = sequence;
            this.layer = layer;
        }

        public String id() { return id; }
        public int order() { return order; }
        private long sequence() { return sequence; }
        public boolean isActive() { return active; }

        public void render() {
            if (active) layer.render();
        }

        @Override
        public void close() {
            if (!active) return;
            active = false;
            registrations.remove(id, this);
        }
    }
}
//#endif
