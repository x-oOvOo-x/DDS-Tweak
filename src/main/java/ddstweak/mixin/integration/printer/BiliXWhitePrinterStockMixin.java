package ddstweak.mixin.integration.printer;
//#if MC >= 12100

import ddstweak.integration.printer.MaterialSupplyPrinterCompat;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Observe Printer's completed material decision without replacing its provider or placement queue.
 * 在打印机完成原生选物判定后观察结果，不替换库存提供器或放置队列。
 */
@Pseudo
@Mixin(targets="me.aleksilassila.litematica.printer.handler.handlers.print.PrintPlacementMaterials",remap=false)
public abstract class BiliXWhitePrinterStockMixin {
    @Inject(method="prepare",at=@At("HEAD"),require=0,remap=false)
    private static void ddstweak$tracePrepareEntry(@Coerce Object plan,Item boxedFallback,
            boolean emptyHandAdjustment,boolean useSwappedHand,CallbackInfoReturnable<?> cir){
        MaterialSupplyPrinterCompat.onPrepareEntered(plan,boxedFallback);
    }

    @Inject(method="prepare",at=@At("RETURN"),require=0,remap=false)
    private static void ddstweak$tracePrepareResult(@Coerce Object plan,Item boxedFallback,
            boolean emptyHandAdjustment,boolean useSwappedHand,CallbackInfoReturnable<?> cir){
        MaterialSupplyPrinterCompat.onPrepareResult(plan,boxedFallback,cir.getReturnValue());
    }
}
//#else
//$$ public final class BiliXWhitePrinterStockMixin {}
//#endif
