package ddstweak.mixin.feature.minihudbeaconhandheldlegacy;

//#if MC >= 11701
import ddstweak.feature.minihudbeacon.BeaconChunkGeometry;
import ddstweak.feature.minihudbeacon.MiniHudBeaconCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * MiniHUD 1.17.1 and 1.18.2-1.20.6 draw the handheld box directly each frame.
 * 旧版在原有即时绘制调用处修正范围，不建立第二套渲染器或缓存。
 */
@Pseudo
//#if MC == 11701
@Mixin(targets = "fi.dy.masa.minihud.renderer.OverlayRendererBeaconRange", remap = false)
//#else
//$$ @Mixin(targets = "fi.dy.masa.minihud.renderer.OverlayRenderer", remap = false)
//#endif
public abstract class MiniHudLegacyHandheldBeaconMixin {
    @ModifyArgs(method = "renderBeaconBoxForPlayer",
            at = @At(value = "INVOKE", remap = false,
                    target = "Lfi/dy/masa/malilib/render/RenderUtils;drawBoxAllSidesBatchedQuads"),
            require = 1, remap = false)
    private static void ddstweak$filledBounds(Args args) {
        applyChunkBounds(args);
    }

    @ModifyArgs(method = "renderBeaconBoxForPlayer",
            at = @At(value = "INVOKE", remap = false,
                    target = "Lfi/dy/masa/malilib/render/RenderUtils;drawBoxAllEdgesBatchedLines"),
            require = 1, remap = false)
    private static void ddstweak$outlineBounds(Args args) {
        applyChunkBounds(args);
    }

    private static void applyChunkBounds(Args args) {
        double width = ((Number) args.get(3)).doubleValue()
                - ((Number) args.get(0)).doubleValue();
        int level = BeaconChunkGeometry.levelFromVanillaWidth(width);
        if (level == 0) return;

        Minecraft mc = Minecraft.getInstance();
        AABB bounds = MiniHudBeaconCompat.handheldBox(mc.level, mc.player, level, mc);
        if (bounds == null) return;

        args.set(0, Double.valueOf(bounds.minX));
        args.set(1, Double.valueOf(bounds.minY));
        args.set(2, Double.valueOf(bounds.minZ));
        args.set(3, Double.valueOf(bounds.maxX));
        args.set(4, Double.valueOf(bounds.maxY));
        args.set(5, Double.valueOf(bounds.maxZ));
    }
}
//#endif
