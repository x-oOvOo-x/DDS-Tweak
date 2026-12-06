package ddstweak.mixin.feature.minihudbeaconplaced;

//#if MC >= 11701
import ddstweak.feature.minihudbeacon.MiniHudBeaconCompat;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * MiniHUD 1.17-1.20.6 renders both passes in renderBeaconBox with double coords.
 * 旧版通过原有单次信标绘制同时修正填充面和轮廓线。
 */
@Pseudo
@Mixin(targets = "fi.dy.masa.minihud.renderer.OverlayRendererBeaconRange", remap = false)
public abstract class MiniHudLegacyPlacedBeaconMixin {
    @ModifyArgs(method = "renderBeaconBox",
            at = @At(value = "INVOKE", remap = false,
                    target = "Lfi/dy/masa/malilib/render/RenderUtils;drawBoxAllSidesBatchedQuads"),
            require = 0, remap = false)
    private void ddstweak$filledBounds(Args args, @Local(argsOnly = true) BlockPos pos) {
        update(args, pos);
    }

    @ModifyArgs(method = "renderBeaconBox",
            at = @At(value = "INVOKE", remap = false,
                    target = "Lfi/dy/masa/malilib/render/RenderUtils;drawBoxAllEdgesBatchedLines"),
            require = 0, remap = false)
    private void ddstweak$outlineBounds(Args args, @Local(argsOnly = true) BlockPos pos) {
        update(args, pos);
    }

    private static void update(Args args, BlockPos pos) {
        double[] bounds = MiniHudBeaconCompat.placedBox(
                ((Number) args.get(0)).doubleValue(), ((Number) args.get(1)).doubleValue(),
                ((Number) args.get(2)).doubleValue(), ((Number) args.get(3)).doubleValue(),
                ((Number) args.get(4)).doubleValue(), ((Number) args.get(5)).doubleValue(), pos);
        if (bounds == null) return;
        for (int i = 0; i < bounds.length; i++)
            args.set(i, Double.valueOf(bounds[i]));
    }
}
//#endif
