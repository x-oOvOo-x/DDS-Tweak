package ddstweak.feature.portals;

import java.util.EnumSet;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class NetherPortalGeometryTest {
    @Test void standardSlabsPreserveThicknessAndRejectNonstandardBounds() {
        assertTrue(NetherPortalModelLoading.isStandardSlab(new Vector3f(0,0,6), new Vector3f(16,16,10), Direction.Axis.X));
        assertTrue(NetherPortalModelLoading.isStandardSlab(new Vector3f(5,0,0), new Vector3f(11,16,16), Direction.Axis.Z));
        assertFalse(NetherPortalModelLoading.isStandardSlab(new Vector3f(0,0,0), new Vector3f(16,16,16), Direction.Axis.X));
        assertFalse(NetherPortalModelLoading.isStandardSlab(new Vector3f(0,0,8), new Vector3f(16,16,8), Direction.Axis.X));
        assertFalse(NetherPortalModelLoading.isStandardSlab(new Vector3f(0,1,6), new Vector3f(16,16,10), Direction.Axis.X));
    }

    @Test void onlyMissingBoundaryFacesAreAdded() {
        assertEquals(EnumSet.of(Direction.EAST,Direction.WEST,Direction.UP,Direction.DOWN),
                NetherPortalModelLoading.missingSides(Direction.Axis.X, EnumSet.of(Direction.NORTH,Direction.SOUTH)));
        assertEquals(EnumSet.of(Direction.NORTH,Direction.SOUTH,Direction.UP,Direction.DOWN),
                NetherPortalModelLoading.missingSides(Direction.Axis.Z, EnumSet.of(Direction.EAST,Direction.WEST)));
        assertEquals(EnumSet.of(Direction.WEST,Direction.UP,Direction.DOWN),
                NetherPortalModelLoading.missingSides(Direction.Axis.X, EnumSet.of(Direction.NORTH,Direction.SOUTH,Direction.EAST)));
        assertTrue(NetherPortalModelLoading.missingSides(Direction.Axis.X, EnumSet.allOf(Direction.class)).isEmpty());
    }
}
