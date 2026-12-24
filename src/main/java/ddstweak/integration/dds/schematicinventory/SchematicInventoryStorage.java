package ddstweak.integration.dds.schematicinventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

final class SchematicInventoryStorage {
    static final int MAX_POSITIONS_PER_CHUNK = 512;

    private SchematicInventoryStorage() {}

    static boolean isStorageContainer(BlockEntity entity) {
        return entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity
                || entity instanceof ShulkerBoxBlockEntity;
    }

    // Keep one extra in-scope position to distinguish overflow from exact coverage.
    // 仅保留一个额外的范围内坐标，用于区分超限和刚好完整覆盖。
    static List<BlockPos> selectPositions(Iterable<BlockPos> positions, Predicate<BlockPos> inScope) {
        List<BlockPos> selected = new ArrayList<>();
        for (BlockPos pos : positions) {
            if (!inScope.test(pos)) continue;
            selected.add(pos);
            if (selected.size() > MAX_POSITIONS_PER_CHUNK) break;
        }
        return selected;
    }
}
