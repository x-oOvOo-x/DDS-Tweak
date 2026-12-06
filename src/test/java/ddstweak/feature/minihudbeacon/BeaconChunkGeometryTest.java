package ddstweak.feature.minihudbeacon;

//#if MC >= 12111
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BeaconChunkGeometryTest {
    @Test void allPyramidLevelsHaveExpectedSizeAndInclusiveBlockEdges() {
        for (int level = 1; level <= 4; level++) {
            BeaconChunkGeometry.Bounds b = BeaconChunkGeometry.of(0, 0, level);
            assertEquals(level * 32, b.maxX - b.minX);
            assertEquals(level * 32, b.maxZ - b.minZ);
            assertEquals(8 - level * 16, b.minX);
            assertEquals(8 + level * 16, b.maxX);
        }
    }

    @Test void anyBlockInsideSameChunkProducesExactlySameBox() {
        for (int level = 1; level <= 4; level++) {
            BeaconChunkGeometry.Bounds a = BeaconChunkGeometry.of(0, 0, level);
            BeaconChunkGeometry.Bounds b = BeaconChunkGeometry.of(15, 15, level);
            assertEquals(a.minX, b.minX);
            assertEquals(a.maxX, b.maxX);
            assertEquals(a.minZ, b.minZ);
            assertEquals(a.maxZ, b.maxZ);
        }
    }

    @Test void negativeCoordinatesUseFloorDivision() {
        BeaconChunkGeometry.Bounds b = BeaconChunkGeometry.of(-1, -16, 1);
        assertEquals(-24, b.minX);
        assertEquals(8, b.maxX);
        assertEquals(-24, b.minZ);
        assertEquals(8, b.maxZ);
        assertEquals(-8, BeaconChunkGeometry.of(-16, -16, 1).maxX - 16);
        assertEquals(-40, BeaconChunkGeometry.of(-17, -17, 1).minX);
    }

    @Test void onlyAcceptsValidVanillaDisplayWidths() {
        for (int level = 1; level <= 4; level++)
            assertEquals(level, BeaconChunkGeometry.levelFromVanillaWidth(20 * level + 21));
        assertEquals(0, BeaconChunkGeometry.levelFromVanillaWidth(0));
        assertEquals(0, BeaconChunkGeometry.levelFromVanillaWidth(41.5));
        assertThrows(IllegalArgumentException.class, () -> BeaconChunkGeometry.of(0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> BeaconChunkGeometry.of(0, 0, 5));
    }
    @Test void placedVerticesRemainFixedInWorldWhileCameraMoves() {
        int blockX = 31, blockY = 72, blockZ = -17, level = 3;
        int range = level * 10 + 10;
        BeaconChunkGeometry.Bounds bounds = BeaconChunkGeometry.of(blockX, blockZ, level);
        for (double[] camera : new double[][]{{0, 0, 0}, {200.25, 90.5, -400.75}, {-550.5, 25, 800}}) {
            double camX = camera[0], camY = camera[1], camZ = camera[2];
            double minX = blockX - camX - range, minY = blockY - camY - range;
            double minZ = blockZ - camZ - range;
            double maxX = blockX - camX + range + 1;
            double maxZ = blockZ - camZ + range + 1;
            double[] v = BeaconChunkGeometry.placedVertices(
                    minX, minY, minZ, maxX, blockY - camY + 256, maxZ,
                    blockX, blockY, blockZ, -64, 320);
            assertNotNull(v);
            assertEquals(bounds.minX, v[0] + camX, 0.00001);
            assertEquals(-64, v[1] + camY, 0.00001);
            assertEquals(bounds.minZ, v[2] + camZ, 0.00001);
            assertEquals(bounds.maxX, v[3] + camX, 0.00001);
            assertEquals(320, v[4] + camY, 0.00001);
            assertEquals(bounds.maxZ, v[5] + camZ, 0.00001);
        }
    }

    @Test void rendererCompatibilityDoesNotUseObfuscationSensitiveHeightReflection() throws Exception {
        String source = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/ddstweak/feature/minihudbeacon/MiniHudBeaconCompat.java"));
        assertTrue(source.contains("world.getMinBuildHeight()"));
        assertTrue(source.contains("world.getMaxBuildHeight()"));
        assertTrue(source.contains("world.getMinY()"));
        assertTrue(source.contains("world.getMaxY()"));
        // Starting in 1.21.3, Mojang mapped getMinY/getMaxY onto Level.
        // The default 1.21.11 source branch must be the new API, not commented out.
        String heightBranches =
                "        //#if MC >= 12103\n"
                + "        int minY = world.getMinY();\n"
                + "        int maxY = world.getMaxY() + 1;\n"
                + "        //#else\n"
                + "        //$$ int minY = world.getMinBuildHeight();\n"
                + "        //$$ int maxY = world.getMaxBuildHeight();\n"
                + "        //#endif";
        assertTrue(source.replace("\r\n", "\n").contains(heightBranches),
                "The mapped 1.21.3+ height path must be the active default branch");

        assertFalse(source.contains("heightMethod("),
                "Reflective Mojang method names may not exist at Fabric runtime");
        assertTrue(source.contains("chunkRangeEnabled() || freeCameraEnabled()"),
                "CDA chunk aligned preview must always anchor to the real player");
    }

    @Test void modernMixinMatchesVerifiedMiniHudBytecodeLambdas() throws Exception {
        String mixin = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/ddstweak/mixin/feature/minihudbeaconplaced/MiniHudModernPlacedBeaconMixin.java"));
        assertTrue(mixin.contains("lambda$renderQuads$1"));
        assertTrue(mixin.contains("lambda$renderOutlines$1"));
        assertFalse(mixin.contains("lambda$renderOutlines$3"));
    }

    @Test void legacyPlacedRendererRefreshSupportsStatic117AndModernInstanceMethods() throws Exception {
        String source = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/ddstweak/feature/minihudbeacon/MiniHudBeaconCompat.java"));
        assertTrue(source.contains("Modifier.isStatic(placedRefresh.getModifiers())"),
                "MiniHUD 1.17.1 has static setNeedsUpdate and no INSTANCE");
        assertTrue(source.contains("if (placed && placedRefresh != null) placedRefresh.invoke(placedRenderer);"),
                "A static refresh must be invoked with a null target");
    }

    @Test void legacyHandheldMixinCoversBothMiniHudRenderEntryPoints() throws Exception {
        String mixin = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/ddstweak/mixin/feature/minihudbeaconhandheldlegacy/MiniHudLegacyHandheldBeaconMixin.java"));
        assertTrue(mixin.contains("OverlayRendererBeaconRange"));
        assertTrue(mixin.contains("OverlayRenderer"));
        assertTrue(mixin.contains("renderBeaconBoxForPlayer"));
        assertTrue(mixin.contains("drawBoxAllSidesBatchedQuads"));
        assertTrue(mixin.contains("drawBoxAllEdgesBatchedLines"));
        assertTrue(mixin.contains("MiniHudBeaconCompat.handheldBox"));

        String plugin = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/java/ddstweak/mixin/DdsTweakMixinConfigPlugin.java"));
        assertTrue(plugin.contains("MiniHudLegacyHandheldBeaconMixin"));
        String registrations = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/resources/dds-tweak.mixins.json"));
        assertTrue(registrations.contains("feature.minihudbeaconhandheldlegacy.MiniHudLegacyHandheldBeaconMixin"));

        String boundary = java.nio.file.Files.readString(java.nio.file.Path.of(
                "config/version-capability-boundaries.json"));
        assertTrue(boundary.contains("ddstweak/mixin/feature/minihudbeaconhandheldlegacy/"));
        assertTrue(boundary.contains("feature.minihudbeaconhandheldlegacy.MiniHudLegacyHandheldBeaconMixin"));
    }

}
//#endif
