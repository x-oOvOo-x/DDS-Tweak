package ddstweak.core.world.observe;

//#if MC >= 12111
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Client-only, opt-in block-state observations. Only subscribed positions are
 * polled, and only while their chunk is already available on the client.
 *
 * This is periodic observation, not a server-side block-update event stream.
 */
public final class BlockObservationService {
    private static final int MAX_SAMPLES_PER_TICK = 64;
    private static final WatchRegistry<BlockPos, BlockState> WATCHES = new WatchRegistry<>();
    private static ClientLevel activeLevel;

    private BlockObservationService() {}

    public static WatchRegistry<BlockPos, BlockState>.Watch watch(
            ClientLevel level, BlockPos position,
            WatchRegistry.Listener<BlockPos, BlockState> listener) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread() || level == null || level != mc.level) {
            throw new IllegalStateException("Block observations must target the active client world");
        }
        enterWorld(level);
        return WATCHES.watch(position.immutable(), listener);
    }

    public static void tick(ClientLevel level, long deadlineNanos) {
        enterWorld(level);
        if (level == null) return;
        WATCHES.poll(MAX_SAMPLES_PER_TICK, deadlineNanos, System::nanoTime, pos -> {
            ChunkAccess chunk = level.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false);
            if (chunk == null) return WatchRegistry.Snapshot.unavailable();
            return WatchRegistry.Snapshot.available(chunk.getBlockState(pos));
        });
    }

    private static void enterWorld(ClientLevel level) {
        if (activeLevel == level) return;
        WATCHES.clear();
        activeLevel = level;
    }

    public static int watchedPositions() {
        return WATCHES.watchedPositions();
    }
}
//#endif
