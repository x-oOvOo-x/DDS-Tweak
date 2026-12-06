package ddstweak.integration.dds.fakeplayerdistance;

//#if MC >= 12111
import ddstweak.config.Configs;
import ddstweak.core.world.overlay.WorldOverlayBlockRenderer;
import fi.dy.masa.malilib.util.data.Color4f;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Fixed-size translucent side geometry. No block/chunk scan or ticket query. */
final class FakePlayerDistanceOverlay {
    private FakePlayerDistanceOverlay() {}

    static int loadingRgb() { return rgb(Configs.Visual.FAKE_PLAYER_RANGE_LOADING_COLOR.getColor()); }
    static int simulationRgb() { return rgb(Configs.Visual.FAKE_PLAYER_RANGE_SIMULATION_COLOR.getColor()); }
    private static int rgb(Color4f c) {
        return 0xFF000000 | (Math.round(c.r * 255) << 16) | (Math.round(c.g * 255) << 8) | Math.round(c.b * 255);
    }

    static void render() {
        var ranges = FakePlayerDistancePreview.visible();
        var level = Minecraft.getInstance().level;
        if (ranges.isEmpty() || level == null) return;
        int requested = Configs.Visual.FAKE_PLAYER_RANGE_HEIGHT.getIntegerValue();
        boolean full = Configs.Visual.FAKE_PLAYER_RANGE_FULL_HEIGHT.getBooleanValue();
        float face = (float) Configs.Visual.FAKE_PLAYER_RANGE_FACE_ALPHA.getDoubleValue();
        float line = (float) Configs.Visual.FAKE_PLAYER_RANGE_LINE_ALPHA.getDoubleValue();
        if (face == 0 && line == 0) return;
        Color4f loading = Configs.Visual.FAKE_PLAYER_RANGE_LOADING_COLOR.getColor();
        Color4f simulation = Configs.Visual.FAKE_PLAYER_RANGE_SIMULATION_COLOR.getColor();
        boolean showWeak = Configs.Visual.FAKE_PLAYER_RANGE_WEAK.getBooleanValue();
        Color4f weak = Configs.Visual.FAKE_PLAYER_RANGE_WEAK_COLOR.getColor();
        try (WorldOverlayBlockRenderer.Batch batch = WorldOverlayBlockRenderer.beginBatch()) {
            for (var range : ranges) {
                BlockPos center = range.target().blockPosition();
                var height = FakePlayerDistanceRange.height(center.getY(), requested, full, level.getMinY(), level.getHeight());
                if (showWeak) draw(batch, FakePlayerDistanceRange.weakAround(center.getX(), center.getZ(), range.simulation()),
                        height, weak, face * 0.5F, line * 0.7F,
                        range.loading() == range.simulation() + 1 ? -0.02 : 0);
                draw(batch, FakePlayerDistanceRange.around(center.getX(), center.getZ(), range.loading()), height, loading, face, line, 0);
                // Inset the coincident simulation walls a fraction of a block; never change their nominal chunk radius.
                draw(batch, FakePlayerDistanceRange.around(center.getX(), center.getZ(), range.simulation()), height, simulation,
                        range.loading() == range.simulation() ? face * 0.65F : face, line,
                        range.loading() == range.simulation() ? 0.02 : 0);
            }
            batch.draw();
        }
    }

    private static void draw(WorldOverlayBlockRenderer.Batch batch, FakePlayerDistanceRange range,
                             FakePlayerDistanceRange.Height height, Color4f color, float face, float line, double inset) {
        batch.addWalls(range.minX() + inset, height.minY(), range.minZ() + inset,
                range.maxX() + 1 - inset, height.maxY(), range.maxZ() + 1 - inset,
                new Color4f(color.r, color.g, color.b, face), new Color4f(color.r, color.g, color.b, line));
    }
}
//#endif
