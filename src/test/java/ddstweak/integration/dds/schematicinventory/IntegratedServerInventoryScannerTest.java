package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialArea;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

final class IntegratedServerInventoryScannerTest {
    @Test void onlyOrdinaryStorageBlockEntitiesAreEligible() {
        for (Block block : List.of(Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL, Blocks.SHULKER_BOX)) {
            var entity = ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
            assertNotNull(entity);
            assertTrue(SchematicInventoryStorage.isStorageContainer(entity));
        }
        for (Block block : List.of(Blocks.HOPPER, Blocks.FURNACE, Blocks.DISPENSER, Blocks.DROPPER)) {
            var entity = ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
            assertNotNull(entity);
            assertFalse(SchematicInventoryStorage.isStorageContainer(entity));
        }
        assertFalse(SchematicInventoryStorage.isStorageContainer(null));
    }

    @Test void hittingTheCapOnTheLastSlotOfAStepCannotProveAbsence() {
        var complete = SchematicInventorySnapshot.Coverage.COMPLETE;
        var partial = SchematicInventorySnapshot.Coverage.PARTIAL;
        assertEquals(partial, IntegratedServerInventoryScanner.coverage(false, 496 + 16, false));
        assertEquals(complete, IntegratedServerInventoryScanner.coverage(false, 512, true));
        assertEquals(partial, IntegratedServerInventoryScanner.coverage(true, 512, true));
        assertEquals(complete, IntegratedServerInventoryScanner.coverage(false, 511, true));
    }

    @Test void unrelatedBlockEntitiesCannotConsumeBoundAreaLimit() {
        MaterialArea area = MaterialArea.create("A", "minecraft:overworld", 0, 64, 0, 0, 64, 0);
        List<BlockPos> positions = new ArrayList<>();
        for (int i = 0; i < 600; i++) positions.add(new BlockPos(1 + i % 15, i / 15, 0));
        BlockPos selected = new BlockPos(0, 64, 0);
        positions.add(selected);
        assertEquals(List.of(selected), IntegratedServerInventoryScanner.areaPositions(area, positions));
    }
    @Test void sharedCandidateLimitCountsOnlyInScopeAndDetectsOverflow() {
        List<BlockPos> positions = new ArrayList<>();
        for (int i = 0; i < 600; i++) positions.add(new BlockPos(1, i, 0));
        for (int i = 0; i < 512; i++) positions.add(new BlockPos(0, i, 0));
        var selected = SchematicInventoryStorage.selectPositions(positions, pos -> pos.getX() == 0);
        assertEquals(512, selected.size());
        positions.add(new BlockPos(0, 512, 0));
        positions.add(new BlockPos(0, 513, 0));
        selected = SchematicInventoryStorage.selectPositions(positions, pos -> pos.getX() == 0);
        assertEquals(513, selected.size());
        assertEquals(new BlockPos(0, 512, 0), selected.get(512));
    }
}
