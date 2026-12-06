package ddstweak.core.world.overlay;

//#if MC >= 12111
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorldOverlayLayerRegistryTest {
    @Test
    void rendersByOrderAndStableRegistrationSequence() {
        WorldOverlayLayerRegistry registry = new WorldOverlayLayerRegistry();
        List<String> calls = new ArrayList<>();
        registry.register("late", 20, () -> calls.add("late"));
        registry.register("first", 10, () -> calls.add("first"));
        registry.register("second", 10, () -> calls.add("second"));
        registry.orderedLayers().forEach(WorldOverlayLayerRegistry.Registration::render);
        assertEquals(List.of("first", "second", "late"), calls);
    }

    @Test
    void unregisterDuringRenderSnapshotDoesNotCorruptCurrentFrame() {
        WorldOverlayLayerRegistry registry = new WorldOverlayLayerRegistry();
        List<String> calls = new ArrayList<>();
        WorldOverlayLayerRegistry.Registration[] first = new WorldOverlayLayerRegistry.Registration[1];
        first[0] = registry.register("first", 0, () -> {
            calls.add("first");
            first[0].close();
        });
        registry.register("second", 1, () -> calls.add("second"));
        List<WorldOverlayLayerRegistry.Registration> frame = registry.orderedLayers();
        frame.forEach(WorldOverlayLayerRegistry.Registration::render);
        assertEquals(List.of("first", "second"), calls);
        assertEquals(1, registry.size());
    }

    @Test
    void rejectsDuplicateIdsAndCapsLayerCount() {
        WorldOverlayLayerRegistry registry = new WorldOverlayLayerRegistry();
        registry.register("same", 0, () -> {});
        assertThrows(IllegalStateException.class, () -> registry.register("same", 1, () -> {}));
        for (int i = 1; i < WorldOverlayLayerRegistry.MAX_LAYERS; i++) {
            registry.register("layer-" + i, i, () -> {});
        }
        assertThrows(IllegalStateException.class,
                () -> registry.register("overflow", 0, () -> {}));
    }
}
//#endif
