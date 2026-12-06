package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.core.BlockPos;

/** Horizontal-radius and independent vertical-cap bounds shared by discovery and display. */
final class RedstoneScanBounds {
    private RedstoneScanBounds() {}

    static boolean contains(BlockPos position, BlockPos origin,
                            int horizontalRadius, int verticalRadius) {
        long dx = (long) position.getX() - origin.getX();
        long dy = (long) position.getY() - origin.getY();
        long dz = (long) position.getZ() - origin.getZ();
        long radiusSquared = (long) horizontalRadius * horizontalRadius;
        return dx * dx + dz * dz <= radiusSquared && Math.abs(dy) <= verticalRadius;
    }
}
//#endif
