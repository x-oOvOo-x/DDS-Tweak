package ddstweak.integration.dds.fakeplayerdistance;

//#if MC >= 12111
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class FakePlayerDistanceRangeTest {
    @Test void inclusiveBoundsFollowTheFakeChunkRatherThanItsExactPosition() {
        var bounds = FakePlayerDistanceRange.around(1608, 1608, 3);
        assertEquals(new FakePlayerDistanceRange(1552, 1552, 1663, 1663), bounds);
        assertEquals(bounds, FakePlayerDistanceRange.around(1615, 1600, 3));
        assertEquals(112, bounds.maxX() - bounds.minX() + 1);
    }

    @Test void negativeCoordinatesUseFloorDivisionAndTrackChunkCrossings() {
        assertEquals(new FakePlayerDistanceRange(-48, -48, 31, 31),
                FakePlayerDistanceRange.around(-1, -16, 2));
        assertEquals(new FakePlayerDistanceRange(-32, -32, 47, 47),
                FakePlayerDistanceRange.around(0, 0, 2));
    }

    @Test void maximumRadiusIncludesTheCenterAndBothOuterEdges() {
        var bounds = FakePlayerDistanceRange.around(0, 0, 32);
        assertEquals(new FakePlayerDistanceRange(-512, -512, 527, 527), bounds);
        assertEquals(65 * 16, bounds.maxX() - bounds.minX() + 1);
        assertThrows(IllegalArgumentException.class, () -> FakePlayerDistanceRange.around(0, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> FakePlayerDistanceRange.around(0, 0, FakePlayerDistanceRange.MAX_PREVIEW_RADIUS + 1));
    }
    @Test void inheritedServerRadiusCanExceedOverrideMaximum() {
        assertTrue(FakePlayerDistanceRange.validRadius(64));
        var bounds = FakePlayerDistanceRange.around(0, 0, 64);
        assertEquals(new FakePlayerDistanceRange(-1024, -1024, 1039, 1039), bounds);
        assertEquals(129 * 16, bounds.maxX() - bounds.minX() + 1);
        var weak = FakePlayerDistanceRange.weakAround(0, 0, 64);
        assertEquals(131 * 16, weak.maxX() - weak.minX() + 1);
        assertFalse(FakePlayerDistanceRange.validRadius(Integer.MAX_VALUE));
    }

    @Test void heightClampsAndShiftsAtWorldBoundaries() {
        assertEquals(new FakePlayerDistanceRange.Height(56, 72), FakePlayerDistanceRange.height(64, 16, false, -64, 384));
        assertEquals(new FakePlayerDistanceRange.Height(-64, -48), FakePlayerDistanceRange.height(-64, 16, false, -64, 384));
        assertEquals(new FakePlayerDistanceRange.Height(304, 320), FakePlayerDistanceRange.height(319, 16, false, -64, 384));
        assertEquals(new FakePlayerDistanceRange.Height(-64, 320), FakePlayerDistanceRange.height(64, Integer.MAX_VALUE, false, -64, 384));
        assertEquals(new FakePlayerDistanceRange.Height(-128, 896), FakePlayerDistanceRange.height(30, 16, true, -128, 1024));
    }
    @Test void zeroAndOneAndWeakRingUseNominalChunkWidths() {
        assertEquals(new FakePlayerDistanceRange(0, 0, 15, 15), FakePlayerDistanceRange.around(0, 0, 0));
        assertEquals(new FakePlayerDistanceRange(-16, -16, 31, 31), FakePlayerDistanceRange.around(0, 0, 1));
        assertEquals(FakePlayerDistanceRange.around(0, 0, 1), FakePlayerDistanceRange.weakAround(0, 0, 0));
        assertEquals(FakePlayerDistanceRange.around(0, 0, 2), FakePlayerDistanceRange.weakAround(0, 0, 1));
        var max = FakePlayerDistanceRange.weakAround(0, 0, 32);
        assertEquals(67 * 16, max.maxX() - max.minX() + 1);
        assertEquals(1, FakePlayerDistanceRange.widthInChunks(0));
        assertEquals(3, FakePlayerDistanceRange.widthInChunks(1));
        assertThrows(IllegalArgumentException.class, () -> FakePlayerDistanceRange.weakAround(0, 0, FakePlayerDistanceRange.MAX_PREVIEW_RADIUS + 1));
    }
}
//#endif
