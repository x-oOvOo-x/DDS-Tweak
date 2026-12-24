package ddstweak.mixin.feature.printerqcamute;
//#if MC >= 12111 && MC <= 260300

import ddstweak.feature.printerqcamute.PrinterQcaMute;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerCloseMixin {
    @Inject(method="closeContainer",at=@At("HEAD"))
    private void ddstweak$rememberHiddenClose(CallbackInfo ci) {
        PrinterQcaMute.closing((LocalPlayer)(Object)this);
    }
}
//#else
//$$ public final class LocalPlayerCloseMixin {}
//#endif
