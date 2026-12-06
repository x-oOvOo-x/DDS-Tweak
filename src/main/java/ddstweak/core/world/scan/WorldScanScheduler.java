package ddstweak.core.world.scan;

//#if MC >= 12111
import ddstweak.core.world.overlay.WorldOverlayManager;
import ddstweak.core.world.observe.BlockObservationService;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared client-world scan budget. No server packets or CDA dependency.
 * Scanners submit cooperative tasks; sound events do not use this queue.
 */
public final class WorldScanScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(WorldScanScheduler.class);
    private static final long TICK_BUDGET_NANOS = 2_000_000L;
    private static final ScanTaskQueue TASKS = new ScanTaskQueue();
    private static boolean initialized;

    private WorldScanScheduler() {}

    public static void initialize() {
        if (initialized) return;
        initialized = true;
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            WorldOverlayManager.tick(mc.level);
            long deadline = System.nanoTime() + TICK_BUDGET_NANOS;
            try {
                BlockObservationService.tick(mc.level, deadline);
            } catch (RuntimeException error) {
                LOGGER.error("World inspection observation failed", error);
            }
            try {
                TASKS.tick(mc.level, Math.max(0L, deadline - System.nanoTime()));
            } catch (RuntimeException error) {
                LOGGER.error("World inspection scan task failed", error);
            }
        });
    }

    public static ScanTaskQueue.Handle submit(ClientLevel level, ScanTaskQueue.Task task) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread() || level == null || mc.level != level) {
            throw new IllegalStateException("World scan must target the active client world on the client thread");
        }
        return TASKS.submit(level, task);
    }

    public static void cancelAll() {
        TASKS.clear();
    }
}
//#endif
