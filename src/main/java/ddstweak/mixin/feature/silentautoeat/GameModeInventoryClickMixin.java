package ddstweak.mixin.feature.silentautoeat;

import ddstweak.feature.silentautoeat.SilentAutoEat;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
//#if MC >= 260102
//$$ import net.minecraft.world.inventory.ContainerInput;
//#else
import net.minecraft.world.inventory.ClickType;
//#endif
//#if MC < 11700
//$$ import net.minecraft.world.item.ItemStack;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#else
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

/**
 * Intercepts inventory clicks before local prediction and packet transmission.
 * 在原版客户端预测与发送背包点击包之前检查事务所有权。
 */
@Mixin(value=MultiPlayerGameMode.class,priority=1100)
public abstract class GameModeInventoryClickMixin {
    //#if MC >= 260102
    //$$ @Inject(method="handleContainerInput",at=@At("HEAD"),cancellable=true)
    //$$ private void ddstweak$guardInventoryClick(int menuId,int slot,int button,ContainerInput action,Player player,CallbackInfo ci){
    //$$     if(SilentAutoEat.onInventoryClick(player,menuId,slot,button,action,action==ContainerInput.SWAP,
    //$$             action==ContainerInput.QUICK_MOVE||action==ContainerInput.QUICK_CRAFT||action==ContainerInput.PICKUP_ALL))ci.cancel();
    //$$ }
    //#elseif MC < 11700
    //$$ @Inject(method="handleInventoryMouseClick",at=@At("HEAD"),cancellable=true)
    //$$ private void ddstweak$guardInventoryClick(int menuId,int slot,int button,ClickType action,Player player,CallbackInfoReturnable<ItemStack> cir){
    //$$     if(SilentAutoEat.onInventoryClick(player,menuId,slot,button,action,action==ClickType.SWAP,
    //$$             action==ClickType.QUICK_MOVE||action==ClickType.QUICK_CRAFT||action==ClickType.PICKUP_ALL))cir.setReturnValue(ItemStack.EMPTY);
    //$$ }
    //#else
    @Inject(method="handleInventoryMouseClick",at=@At("HEAD"),cancellable=true)
    private void ddstweak$guardInventoryClick(int menuId,int slot,int button,ClickType action,Player player,CallbackInfo ci){
        if(SilentAutoEat.onInventoryClick(player,menuId,slot,button,action,action==ClickType.SWAP,
                action==ClickType.QUICK_MOVE||action==ClickType.QUICK_CRAFT||action==ClickType.PICKUP_ALL))ci.cancel();
    }
    //#endif
}
