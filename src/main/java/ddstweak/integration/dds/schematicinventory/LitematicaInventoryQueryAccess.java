package ddstweak.integration.dds.schematicinventory;

import fi.dy.masa.litematica.data.EntityDataManager;
import fi.dy.masa.malilib.util.data_syncer.EntityDataRequestTracker;
import net.minecraft.core.BlockPos;

/**
 * Narrow adapter for Litematica's public data-sync settings and shared request queue.
 * 只使用 Litematica 公开设置和请求队列；不修改用户配置，也不创建并行网络通道。
 */
final class LitematicaInventoryQueryAccess {
    private LitematicaInventoryQueryAccess() {}

    static boolean syncEnabled() {
        return EntityDataManager.getInstance().isEnabled();
    }

    static boolean backupEnabled() {
        return EntityDataManager.getInstance().isBackupEnabled();
    }

    static boolean hasServuxServer() {
        return EntityDataManager.getInstance().hasServuxServer();
    }

    static int pendingCount() {
        return tracker().getPendingBlockEntityCount();
    }

    static boolean hasScheduled(BlockPos pos) {
        return tracker().hasScheduledBlockEntity(pos);
    }

    static void schedule(BlockPos pos) {
        tracker().schedulePendingBlockEntity(pos);
    }

    private static EntityDataRequestTracker tracker() {
        return EntityDataManager.getInstance().getRequestTracker();
    }
}
