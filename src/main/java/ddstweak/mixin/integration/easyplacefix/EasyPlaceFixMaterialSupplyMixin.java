package ddstweak.mixin.integration.easyplacefix;
//#if MC >= 260102

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import ddstweak.config.Configs;
import ddstweak.feature.materialsupply.MaterialSupplySmsClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.injection.At;

/**
 * EasyPlaceFix can replace Litematica's legacy placement action entirely.
 * Hook after its loosen-mode material fallback so a valid alternate item is
 * never misclassified as missing, and keep its own placement implementation.
 */
@Pseudo
@Mixin(targets="org.uiop.easyplacefix.util.EasyPlaceHandler",remap=false)
public abstract class EasyPlaceFixMaterialSupplyMixin {
    private static final Logger LOGGER=LogManager.getLogger("DDS Tweak Material Supply");
    private static long lastHookNanos;

    @WrapOperation(
            method="doEasyPlace2",
            at=@At(
                    value="INVOKE",
                    target="Lorg/uiop/easyplacefix/util/EasyPlaceHandler;loosenMode(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/item/ItemStack;",
                    remap=false
            ),
            require=1,
            remap=false
    )
    private static ItemStack ddstweak$afterMaterialFallback(
            ItemStack found,BlockState schematic,Operation<ItemStack> original,
            @Local(ordinal=0) BlockPos target,
            @Local(ordinal=0) ItemStack required){
        ItemStack selected=original.call(found,schematic);
        boolean handled=MaterialSupplySmsClient.handlePickResult(target,required,selected!=null,
                MaterialSupplySmsClient.PlacementPath.EASY_PLACE_FIX);
        long now=System.nanoTime();
        if(LOGGER.isDebugEnabled()&&now-lastHookNanos>=500_000_000L){
            lastHookNanos=now;
            LOGGER.debug("[DT/SMS] mixin_hook path=easy_place_fix enabled={} target={} item={} selected={} intercepted={}",
                    Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue(),
                    target,required==null?null:required.getItem(),selected!=null,handled);
        }
        return handled?null:selected;
    }
}
//#else
//$$ public final class EasyPlaceFixMaterialSupplyMixin {}
//#endif
