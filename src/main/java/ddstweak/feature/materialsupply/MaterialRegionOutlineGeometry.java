package ddstweak.feature.materialsupply;

/** Emits twelve solid, non-overlapping edge bars for a cuboid.
 * 将长方体轮廓分解为十二根不重叠的实体棱条。 */
final class MaterialRegionOutlineGeometry {
    private MaterialRegionOutlineGeometry() {}

    @FunctionalInterface
    interface BoxConsumer {
        void add(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);
    }

    static void forEachBar(double minX, double minY, double minZ,
                           double maxX, double maxY, double maxZ,
                           double width, BoxConsumer consumer) {
        double half = width / 2;
        if (!(width > 0 && width < Math.min(maxX - minX, Math.min(maxY - minY, maxZ - minZ)))) {
            throw new IllegalArgumentException("Invalid outline dimensions");
        }

        // X bars own the eight corners; Y and Z bars stop at the adjacent bars.
        // X 轴棱条包含八个角，Y/Z 轴棱条止于相邻棱条，避免体积重叠。
        for (double y : new double[]{minY, maxY}) {
            for (double z : new double[]{minZ, maxZ}) {
                consumer.add(minX - half, y - half, z - half, maxX + half, y + half, z + half);
            }
        }
        for (double x : new double[]{minX, maxX}) {
            for (double z : new double[]{minZ, maxZ}) {
                consumer.add(x - half, minY + half, z - half, x + half, maxY - half, z + half);
            }
            for (double y : new double[]{minY, maxY}) {
                consumer.add(x - half, y - half, minZ + half, x + half, y + half, maxZ - half);
            }
        }
    }
}
