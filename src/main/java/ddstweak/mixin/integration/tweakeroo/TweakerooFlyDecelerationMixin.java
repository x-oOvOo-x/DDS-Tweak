package ddstweak.mixin.integration.tweakeroo;

import ddstweak.feature.tweakeroofly.TweakerooFlyDecelerationCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Handles only the original early return in Tweakeroo's deceleration helper.
 * 仅处理 Tweakeroo 减速方法原有的提前返回分支，避免重复减速。
 */
@Pseudo
@Mixin(targets = "fi.dy.masa.tweakeroo.util.MiscUtils", remap = false)
public abstract class TweakerooFlyDecelerationMixin {
    @Inject(method = "handlePlayerDeceleration", at = @At(value = "RETURN", ordinal = 0),
            remap = false, require = 0)
    private static void ddstweak$onSkippedDeceleration(CallbackInfo ci) {
        TweakerooFlyDecelerationCompat.onTweakerooEarlyReturn();
    }
}
