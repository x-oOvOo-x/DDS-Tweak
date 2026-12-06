package ddstweak.core.world.overlay;

//#if MC >= 12111
import fi.dy.masa.malilib.event.RenderEventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

import java.util.List;

public final class WorldOverlayManager {
    private static final WorldOverlayLayerRegistry LAYERS = new WorldOverlayLayerRegistry();
    private static final WorldTargetRegistry TARGETS = new WorldTargetRegistry();
    private static ClientLevel activeLevel;
    private static boolean initialized;

    private WorldOverlayManager() {}

    public static void initialize() {
        if (initialized) return;
        initialized = true;
        RenderEventHandler.getInstance().registerWorldLastRenderer(WorldOverlayRenderer.INSTANCE);
    }

    public static void tick(ClientLevel level) {
        if (level == null) {
            activeLevel = null;
            TARGETS.clear();
            return;
        }
        activeLevel = level;
        TARGETS.enterWorld(level, level.dimension().toString());
    }

    public static WorldOverlayLayerRegistry.Registration registerLayer(
            String id, int order, WorldOverlayLayerRegistry.Layer layer) {
        return LAYERS.register(id, order, layer);
    }

    public static WorldTargetRegistry.Target createTarget(
            String id, ClientLevel level, BlockPos pos, String label, int priority) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread() || level == null || level != mc.level || level != activeLevel) {
            throw new IllegalArgumentException("Target requires the active client world on the client thread");
        }
        String dimension = level.dimension().toString();
        WorldTargetRegistry.Target target = new WorldTargetRegistry.Target(id, dimension, pos, label, priority);
        if (!TARGETS.put(target)) {
            throw new IllegalStateException("Target does not belong to the active client world");
        }
        return target;
    }

    public static boolean removeTarget(String id) {
        return TARGETS.remove(id);
    }

    public static List<WorldTargetRegistry.Target> targets() {
        return TARGETS.snapshot();
    }

    static WorldOverlayLayerRegistry layers() {
        return LAYERS;
    }
}
//#endif
