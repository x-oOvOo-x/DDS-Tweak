package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import ddstweak.core.world.overlay.WorldOverlayBlockRenderer;
import fi.dy.masa.malilib.util.data.Color4f;
import net.minecraft.core.BlockPos;

/**
 * Renders source-only blocks pink; active receivers, actuators and locked blocks red.
 * 信号源粉色；激活接收器、执行机构、锁定元件红色；未锁漏斗绿色；QC 候选橙色。
 */
public final class RedstoneInspectorRenderer {
    private static final Color4f SOURCE_FILL = new Color4f(1.0F, 0.38F, 0.64F, 0.14F);
    private static final Color4f SOURCE_OUTLINE = new Color4f(1.0F, 0.38F, 0.64F, 0.90F);
    private static final Color4f LOCKED_FILL = new Color4f(0.95F, 0.12F, 0.12F, 0.14F);
    private static final Color4f LOCKED_OUTLINE = new Color4f(0.95F, 0.12F, 0.12F, 0.90F);
    private static final Color4f ACTIVE_FILL = new Color4f(0.95F, 0.12F, 0.12F, 0.14F);
    private static final Color4f ACTIVE_OUTLINE = new Color4f(0.95F, 0.12F, 0.12F, 0.90F);
    private static final Color4f HOPPER_UNLOCKED_FILL = new Color4f(0.18F, 0.82F, 0.30F, 0.14F);
    private static final Color4f HOPPER_UNLOCKED_OUTLINE = new Color4f(0.18F, 0.82F, 0.30F, 0.90F);
    private static final Color4f BUD_CANDIDATE_FILL = new Color4f(1.0F, 0.58F, 0.10F, 0.14F);
    private static final Color4f BUD_CANDIDATE_OUTLINE = new Color4f(1.0F, 0.58F, 0.10F, 0.90F);

    private RedstoneInspectorRenderer() {}

    static void render() {
        var observations = RedstoneInspectorFeature.visible();
        if (observations.isEmpty()) return;

        try (WorldOverlayBlockRenderer.Batch batch = WorldOverlayBlockRenderer.beginBatch()) {
            for (RedstoneBlockObservation observation : observations) {
                BlockPos position = observation.position();
                switch (RedstoneInspectorFeature.overlayState(position)) {
                    case SOURCE_ACTIVE -> batch.add(position, SOURCE_FILL, SOURCE_OUTLINE);
                    case LOCKED -> batch.add(position, LOCKED_FILL, LOCKED_OUTLINE);
                    case ACTIVE -> batch.add(position, ACTIVE_FILL, ACTIVE_OUTLINE);
                    case HOPPER_UNLOCKED -> batch.add(position, HOPPER_UNLOCKED_FILL, HOPPER_UNLOCKED_OUTLINE);
                    case BUD_CANDIDATE -> batch.add(position, BUD_CANDIDATE_FILL, BUD_CANDIDATE_OUTLINE);
                    case HIDDEN -> { }
                }
            }
            batch.draw();
        }
    }
}
//#endif
