package ddstweak.feature.minihudbeacon;

//#if MC >= 11701
/**
 * Horizontal effect bounds shared by placed and handheld MiniHUD overlays.
 * 与 CDA 的区块对齐效果范围保持一致；最大坐标为排他上界。
 */
public final class BeaconChunkGeometry {
    private BeaconChunkGeometry() {}

    public static Bounds of(int blockX, int blockZ, int level) {
        if (level < 1 || level > 4) throw new IllegalArgumentException("beacon level");
        int radius = (level - 1) * 16 + 8;
        int x = Math.floorDiv(blockX, 16) * 16;
        int z = Math.floorDiv(blockZ, 16) * 16;
        return new Bounds(x - radius, z - radius, x + 16 + radius, z + 16 + radius);
    }

    public static int levelFromVanillaWidth(double width) {
        int level = (int) Math.round(((width - 1) / 2 - 10) / 10);
        return level >= 1 && level <= 4 && Math.abs(width - (level * 20 + 21)) < 0.1 ? level : 0;
    }

    /**
     * MiniHUD vertices are relative to the camera position used when its VBO is built.
     * Reconstruct the beacon's relative anchor from that SAME vertex box, rather than
     * reading Minecraft's current camera (which may belong to a free-camera renderer).
     */
    public static double[] placedVertices(double minX, double minY, double minZ,
                                          double maxX, double maxY, double maxZ,
                                          int blockX, int blockY, int blockZ,
                                          int minWorldY, int maxWorldY) {
        int level = levelFromVanillaWidth(maxX - minX);
        if (level == 0 || maxWorldY <= minWorldY) return null;
        int radius = level * 10 + 10;
        Bounds b = of(blockX, blockZ, level);
        double relativeX = minX + radius - blockX;
        double relativeY = minY + radius - blockY;
        double relativeZ = minZ + radius - blockZ;
        return new double[]{
                b.minX + relativeX, minWorldY + relativeY, b.minZ + relativeZ,
                b.maxX + relativeX, maxWorldY + relativeY, b.maxZ + relativeZ
        };
    }

    public static final class Bounds {
        public final int minX, minZ, maxX, maxZ;

        private Bounds(int minX, int minZ, int maxX, int maxZ) {
            this.minX = minX;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxZ = maxZ;
        }
    }
}
//#endif
