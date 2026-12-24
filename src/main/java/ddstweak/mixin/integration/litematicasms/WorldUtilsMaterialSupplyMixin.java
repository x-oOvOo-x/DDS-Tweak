package ddstweak.mixin.integration.litematicasms;
//#if MC >= 12111

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import ddstweak.config.Configs;
import ddstweak.feature.materialsupply.MaterialSupplySmsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Litematica 1.21.11+ defaults EASY_PLACE_POST_REWRITE to false and executes
 * WorldUtils.doEasyPlaceAction for legacy Easy Place.
 * Litematica 1.21.11+ 默认关闭 EASY_PLACE_POST_REWRITE，旧版 Easy Place 经由
 * WorldUtils.doEasyPlaceAction 执行。
 */
@Pseudo
@Mixin(targets="fi.dy.masa.litematica.util.WorldUtils",remap=false)
public abstract class WorldUtilsMaterialSupplyMixin {
    private static final Logger LOGGER=LogManager.getLogger("DDS Tweak Material Supply");
    private static long lastEntryNanos,lastHookNanos;
    // Only set when SMS deliberately intercepts the native missing-item path.
    private static boolean materialRequestIntercepted;

    @Inject(method="doEasyPlaceAction",at=@At("HEAD"),require=1,remap=false)
    private static void ddstweak$traceLegacyEntry(Minecraft mc,
            CallbackInfoReturnable<InteractionResult> ci){
        materialRequestIntercepted=false;
        if(!LOGGER.isDebugEnabled())return;
        long now=System.nanoTime();
        if(now-lastEntryNanos<2_000_000_000L)return;
        lastEntryNanos=now;
        LOGGER.debug("[DT/SMS] litematica_legacy_easyplace_enter enabled={}",
                Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue());
    }

    @WrapOperation(
            method="doEasyPlaceAction",
            at=@At(
                    value="INVOKE",
                    //#if MC >= 260000
                    //$$ target="Lfi/dy/masa/litematica/util/EntityUtils;getUsedHandForItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/InteractionHand;",
                    //#else
                    target="Lfi/dy/masa/litematica/util/EntityUtils;getUsedHandForItem(Lnet/minecraft/class_1657;Lnet/minecraft/class_1799;)Lnet/minecraft/class_1268;",
                    //#endif
                    remap=false
            ),
            require=1,
            remap=false
    )
    private static InteractionHand ddstweak$legacyHand(Player player,ItemStack requiredStack,
            Operation<InteractionHand> original,
            @Local(ordinal=0) BlockPos target,
            @Local(ordinal=0) BlockHitResult trace){
        InteractionHand hand=original.call(player,requiredStack);
        if(target==null||trace==null)return hand;
        ItemStack actual=hand==null?ItemStack.EMPTY:player.getItemInHand(hand);
        boolean available=!actual.isEmpty()&&actual.getItem()==requiredStack.getItem();
        boolean handled=MaterialSupplySmsClient.handlePickResult(target,requiredStack,available,
                MaterialSupplySmsClient.PlacementPath.LEGACY);
        long now=System.nanoTime();
        if(LOGGER.isDebugEnabled()&&now-lastHookNanos>=500_000_000L){
            lastHookNanos=now;
            LOGGER.debug("[DT/SMS] mixin_hook path=legacy enabled={} target={} item={} hand={} available={} intercepted={}",
                    Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue(),
                    target,requiredStack.getItem(),hand,available,handled);
        }
        if(handled)materialRequestIntercepted=true;
        return handled?null:hand;
    }

    @ModifyReturnValue(method="doEasyPlaceAction",at=@At("RETURN"),require=1,remap=false)
    private static InteractionResult ddstweak$acceptedMaterialRequest(InteractionResult result){
        boolean intercepted=materialRequestIntercepted;
        materialRequestIntercepted=false;
        // Litematica's public wrapper prints easy_place_fail for FAIL. A
        // deliberate SMS shortage interception has already been handled and
        // must not be mistaken for a failed user placement. All genuine
        // Litematica failures retain the original result.
        return intercepted&&result==InteractionResult.FAIL
                ?InteractionResult.SUCCESS:result;
    }
}
//#else
//$$ public final class WorldUtilsMaterialSupplyMixin {}
//#endif
