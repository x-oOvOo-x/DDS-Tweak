package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RedstoneInspectorRangeTest {
    @Test
    void usesHorizontalRadiusAndIndependentVerticalCap() {
        BlockPos origin = new BlockPos(0, 64, 0);

        assertTrue(RedstoneScanBounds.contains(new BlockPos(24, 88, 0), origin, 24, 24));
        assertTrue(RedstoneScanBounds.contains(new BlockPos(64, 96, 0), origin, 64, 32));
        assertTrue(RedstoneScanBounds.contains(new BlockPos(0, 32, 0), origin, 24, 32));
    }

    @Test
    void rejectsPositionsOutsideHorizontalRadiusOrVerticalCap() {
        BlockPos origin = new BlockPos(0, 64, 0);

        assertFalse(RedstoneScanBounds.contains(new BlockPos(24, 64, 1), origin, 24, 24));
        assertFalse(RedstoneScanBounds.contains(new BlockPos(25, 64, 0), origin, 24, 24));
        assertFalse(RedstoneScanBounds.contains(new BlockPos(0, 89, 0), origin, 24, 24));
        assertFalse(RedstoneScanBounds.contains(new BlockPos(0, 97, 0), origin, 64, 32));
    }
}
//#endif
