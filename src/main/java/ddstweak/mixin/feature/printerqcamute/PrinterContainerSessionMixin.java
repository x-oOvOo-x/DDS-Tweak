package ddstweak.mixin.feature.printerqcamute;
//#if MC >= 12111 && MC <= 260300

import ddstweak.feature.printerqcamute.PrinterQcaMute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional compatibility with Yur1Ca's confirmed quick-shulker session. */
@Pseudo
@Mixin(targets="me.aleksilassila.litematica.printer.integration.quickshulker.QuickShulkerContainerSession",remap=false)
public abstract class PrinterContainerSessionMixin {
    // The method name belongs to Printer. Do not hardcode a Minecraft descriptor:
    // 1.21.11 release JARs use intermediary, 26.x JARs use official names.
    @Inject(method="bindOwnedMenu",at=@At("TAIL"),require=0,remap=false)
    private void ddstweak$confirmedAutomaticMenu(CallbackInfo ci) {
        PrinterQcaMute.confirmedSession(this);
    }
}
//#else
//$$ public final class PrinterContainerSessionMixin {}
//#endif
