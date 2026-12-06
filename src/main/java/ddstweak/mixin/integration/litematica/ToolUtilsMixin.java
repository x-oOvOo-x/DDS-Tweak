package ddstweak.mixin.integration.litematica;

import ddstweak.feature.litematicareplace.runtime.LitematicaReplaceFeature;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fi.dy.masa.litematica.util.ToolUtils", remap = false)
public abstract class ToolUtilsMixin {
    // Choose the enhanced route before the native command branch.
    // 在原生命令分支之前确定增强执行路径。
    @Inject(method = "fillSelectionVolumes", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ddstweak$replacePreservingState(Minecraft mc, BlockState state, BlockState stateToReplace,
                                                        CallbackInfo ci) {
        if (LitematicaReplaceFeature.handle(mc, state, stateToReplace)) ci.cancel();
    }
}
