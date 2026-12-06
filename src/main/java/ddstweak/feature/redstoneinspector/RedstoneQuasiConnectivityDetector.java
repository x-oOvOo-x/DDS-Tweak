package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.function.Predicate;

/**
 * Finds inactive vanilla QC-capable blocks powered in the upper activation space, but not directly.
 * 检查上方激活空间受电而目标位置未直接受电的准连接候选。
 *
 * This is a client-side candidate heuristic, never evidence of a server pending-update queue.
 * 这是客户端候选判断，不代表服务端存在待处理的方块更新。
 */
public final class RedstoneQuasiConnectivityDetector {
    private RedstoneQuasiConnectivityDetector() {}

    public static boolean isCandidate(ClientLevel level, RedstoneBlockObservation observation) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread() || level == null || level != minecraft.level || observation == null
                || !level.dimension().toString().equals(observation.dimension())) {
            return false;
        }
        return isCandidate(observation, level::hasChunkAt, level::hasNeighborSignal);
    }

    static boolean isCandidate(RedstoneBlockObservation observation,
                               Predicate<BlockPos> isLoaded,
                               Predicate<BlockPos> hasNeighborSignal) {
        if (observation == null || !RedstoneBlockCatalog.isQuasiConnectivityBlock(observation.blockId())) {
            return false;
        }
        RedstoneObservedStatus status = RedstoneObservedStatus.of(observation);
        if (status != RedstoneObservedStatus.RETRACTED && status != RedstoneObservedStatus.NOT_TRIGGERED) {
            return false;
        }
        BlockPos upperActivationSpace = observation.position().above();
        if (!isLoaded.test(observation.position()) || !isLoaded.test(upperActivationSpace)) return false;
        for (Direction direction : Direction.values()) {
            if (!isLoaded.test(upperActivationSpace.relative(direction))
                    || !isLoaded.test(observation.position().relative(direction))) return false;
        }
        // Upper-space power is not QC-specific if the target also has direct power.
        // This remains an estimate of client-observed conditions, not a BUD event.
        return hasNeighborSignal.test(upperActivationSpace)
                && !hasNeighborSignal.test(observation.position());
    }
}
//#endif
