package ddstweak.feature.portals;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class PortalSideRenderingContractTest {
    @Test
    void excludesTheTopButAllowsExposedSidesAndUnderside() {
        assertFalse(PortalSideRenderingFeature.shouldRenderExposedEndPortalFace(Direction.UP, false, false));
        assertTrue(PortalSideRenderingFeature.shouldRenderExposedEndPortalFace(Direction.DOWN, false, false));

        for (Direction direction : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            assertTrue(PortalSideRenderingFeature.shouldRenderExposedEndPortalFace(direction, false, false));
        }
    }

    @Test
    void adjacentPortalAndSolidBlocksOccludeExposedFaces() {
        for (Direction direction : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            assertFalse(PortalSideRenderingFeature.shouldRenderExposedEndPortalFace(direction, true, false));
            assertFalse(PortalSideRenderingFeature.shouldRenderExposedEndPortalFace(direction, false, true));
        }
    }
}
