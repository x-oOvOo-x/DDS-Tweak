package ddstweak.feature.blocksoundtracker;

//#if MC >= 12111
import ddstweak.core.world.overlay.WorldOverlayBlockRenderer;
import fi.dy.masa.malilib.util.data.Color4f;

/**
 * Purple translucent markers for captured sound locations.
 * 在已记录的声音位置绘制紫色半透明标记。
 */
public final class BlockSoundRenderer {
    private static final Color4f OUTLINE = new Color4f(0.659F, 0.333F, 0.969F, 0.90F);
    private static final Color4f FILL = new Color4f(0.659F, 0.333F, 0.969F, 0.14F);

    private BlockSoundRenderer() {}

    static void render() {
        var markers = BlockSoundTracker.visible();
        if (markers.isEmpty()) return;

        try (WorldOverlayBlockRenderer.Batch batch = WorldOverlayBlockRenderer.beginBatch()) {
            for (BlockSoundTracker.Marker marker : markers) {
                batch.add(marker.pos(), FILL, OUTLINE);
            }
            batch.draw();
        }
    }
}
//#endif
