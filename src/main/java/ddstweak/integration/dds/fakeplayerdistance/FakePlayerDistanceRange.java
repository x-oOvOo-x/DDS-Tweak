package ddstweak.integration.dds.fakeplayerdistance;

//#if MC >= 12111
/** Inclusive block bounds of the selected fake's nominal square chunk contribution.
 * 假人名义区块贡献范围的包含式方块边界，不代表实际票据快照。 */
record FakePlayerDistanceRange(int minX, int minZ, int maxX, int maxZ) {
    // Bound incoming render radii independently of the configurable 0–32 override.
    // 渲染半径独立于 0～32 配置上限，限制异常网络数据。
    static final int MAX_PREVIEW_RADIUS = 1024;

    static boolean validRadius(int radius) { return radius >= 0 && radius <= MAX_PREVIEW_RADIUS; }

    /** Inclusive lower and exclusive upper Y, translated intact at either world boundary. */
    record Height(int minY, int maxY) {}
    static Height height(int centerY, int requested, boolean full, int worldMinY, int worldHeight) {
        if (worldHeight <= 0) throw new IllegalArgumentException("Invalid dimension height");
        int size = full ? worldHeight : Math.max(1, Math.min(requested, worldHeight));
        int upper = worldMinY + worldHeight;
        long desired = (long) centerY - size / 2;
        int low = (int) Math.max(worldMinY, Math.min(desired, (long) upper - size));
        return new Height(low, low + size);
    }

    static FakePlayerDistanceRange around(int blockX, int blockZ, int radius) {
        if (!validRadius(radius)) throw new IllegalArgumentException("Invalid preview radius");
        return bounds(blockX, blockZ, radius);
    }

    /** Nominal first propagated ring around the entity-ticking contribution, not live tickets. */
    static FakePlayerDistanceRange weakAround(int blockX, int blockZ, int simulationRadius) {
        if (!validRadius(simulationRadius)) throw new IllegalArgumentException("Invalid simulation radius");
        return bounds(blockX, blockZ, simulationRadius + 1);
    }

    static int widthInChunks(int radius) {
        return radius * 2 + 1;
    }

    private static FakePlayerDistanceRange bounds(int blockX, int blockZ, int radius) {
        int cx = Math.floorDiv(blockX, 16), cz = Math.floorDiv(blockZ, 16);
        return new FakePlayerDistanceRange(
                (cx - radius) * 16, (cz - radius) * 16,
                (cx + radius) * 16 + 15, (cz + radius) * 16 + 15);
    }
}
//#endif
