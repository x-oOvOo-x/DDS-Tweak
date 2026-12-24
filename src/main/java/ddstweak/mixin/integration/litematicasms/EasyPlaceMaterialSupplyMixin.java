package ddstweak.mixin.integration.litematicasms;
//#if MC >= 12100

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import ddstweak.config.Configs;
import ddstweak.feature.materialsupply.MaterialSupplySmsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Detects a genuine missing Easy Place hand after Litematica resolves its target.
 * The legacy picker can return MAIN_HAND even when it failed to find the item,
 * so that path also verifies the actual hand stack.
 */
@Pseudo
@Mixin(targets="fi.dy.masa.litematica.util.EasyPlaceUtils",remap=false)
public abstract class EasyPlaceMaterialSupplyMixin {
    private static final Logger LOGGER=LogManager.getLogger("DDS Tweak Material Supply");
    private static long lastTraceNanos;
    private static long lastEntryNanos;

    //#if MC >= 260400
    //$$ @Inject(method="handleEasyPlace",at=@At("HEAD"),require=1,remap=false)
    //#else
    @Inject(method="handleEasyPlace",at=@At("HEAD"),require=0,remap=false)
    //#endif
    private static void ddstweak$traceEntry(CallbackInfoReturnable<?> ci){
        if(!LOGGER.isDebugEnabled())return;
        long now=System.nanoTime();
        if(now-lastEntryNanos<2_000_000_000L)return;
        lastEntryNanos=now;
        LOGGER.debug("[DT/SMS] litematica_post_rewrite_enter enabled={}",
                Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue());
    }

    @Shadow(remap=false) private static boolean isFirstClickEasyPlace;

    @WrapOperation(
            method="handleEasyPlace",
            at=@At(
                    value="INVOKE",
                    //#if MC >= 260000
                    //$$ target="Lfi/dy/masa/litematica/util/PickBlockUtils;doPickBlockForStack(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/InteractionHand;",
                    //#else
                    target="Lfi/dy/masa/litematica/util/PickBlockUtils;doPickBlockForStack(Lnet/minecraft/class_1799;)Lnet/minecraft/class_1268;",
                    //#endif
                    remap=false
            ),
            require=0,
            remap=false
    )
    private static InteractionHand ddstweak$legacyPickBlock(ItemStack requiredStack,
            Operation<InteractionHand> original,
            @Local(ordinal=0) BlockPos targetBlockPos,
            @Local(ordinal=1) BlockHitResult clickPosition){
        InteractionHand hand=original.call(requiredStack);
        if(clickPosition==null){
            trace("legacy",targetBlockPos,requiredStack,false,hand,false);
            return hand;
        }
        boolean available=hasRequiredItemInHand(requiredStack,hand);
        boolean handled=MaterialSupplySmsClient.handlePickResult(targetBlockPos,requiredStack,available);
        trace("legacy",targetBlockPos,requiredStack,true,hand,handled);
        if(handled){
            isFirstClickEasyPlace=false;
            return null;
        }
        return hand;
    }

    @WrapOperation(
            method="handleEasyPlace",
            at=@At(
                    value="INVOKE",
                    //#if MC >= 260000
                    //$$ target="Lfi/dy/masa/litematica/util/EntityUtils;getUsedHandForItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/InteractionHand;",
                    //#else
                    target="Lfi/dy/masa/litematica/util/EntityUtils;getUsedHandForItem(Lnet/minecraft/class_1657;Lnet/minecraft/class_1799;)Lnet/minecraft/class_1268;",
                    //#endif
                    remap=false
            ),
            //#if MC >= 260400
            //$$ require=1,
            //#else
            require=0,
            //#endif
            remap=false
    )
    private static InteractionHand ddstweak$modernHand(Player player,ItemStack requiredStack,
            Operation<InteractionHand> original,
            @Local(ordinal=0) BlockPos targetBlockPos,
            @Local(ordinal=1) BlockHitResult clickPosition){
        InteractionHand hand=original.call(player,requiredStack);
        if(clickPosition==null){
            trace("modern",targetBlockPos,requiredStack,false,hand,false);
            return hand;
        }
        boolean handled=MaterialSupplySmsClient.handlePickResult(targetBlockPos,requiredStack,hand!=null);
        trace("modern",targetBlockPos,requiredStack,true,hand,handled);
        if(handled){
            isFirstClickEasyPlace=false;
            return null;
        }
        return hand;
    }

    private static void trace(String path,BlockPos target,ItemStack required,
                              boolean clickPositionValid,InteractionHand hand,boolean handled){
        if(!LOGGER.isDebugEnabled())return;
        long now=System.nanoTime();
        if(now-lastTraceNanos<500_000_000L)return;
        lastTraceNanos=now;
        LOGGER.debug("[DT/SMS] mixin_hook path={} enabled={} target={} item={} clickPositionValid={} hand={} intercepted={}",
                path,Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue(),
                target,required.getItem(),clickPositionValid,hand,handled);
    }

    private static boolean hasRequiredItemInHand(ItemStack requiredStack,InteractionHand hand){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||hand==null)return false;
        ItemStack actual=mc.player.getItemInHand(hand);
        return !actual.isEmpty()&&actual.getItem()==requiredStack.getItem();
    }
}
//#else
//$$ public final class EasyPlaceMaterialSupplyMixin {}
//#endif
