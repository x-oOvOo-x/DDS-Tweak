package ddstweak.mixin.feature.silentautoeat;

import ddstweak.feature.silentautoeat.SilentAutoEat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#if MC >= 11800
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#endif

// Arbitrates explicit item use and attack during Auto Eat transactions.
// 自动进食事务期间协调玩家主动使用与攻击输入。
@Mixin(Minecraft.class)
public abstract class MinecraftInputMixin {
    @Inject(method="startUseItem",at=@At("HEAD"),cancellable=true)
    private void ddstweak$silentAutoEatUse(CallbackInfo ci){
        if(SilentAutoEat.onExplicitUse((Minecraft)(Object)this))ci.cancel();
    }

    //#if MC >= 11800
    @Inject(method="startAttack",at=@At("HEAD"),cancellable=true)
    private void ddstweak$silentAutoEatAttack(CallbackInfoReturnable<Boolean> cir){
        if(SilentAutoEat.onExplicitUse((Minecraft)(Object)this))cir.setReturnValue(false);
    }
    //#else
    //$$ @Inject(method="startAttack",at=@At("HEAD"),cancellable=true)
    //$$ private void ddstweak$silentAutoEatAttack(CallbackInfo ci){
    //$$     if(SilentAutoEat.onExplicitUse((Minecraft)(Object)this))ci.cancel();
    //$$ }
    //#endif

    // Consume the actual swap-key event, not just its held state.
    // 拦截实际副手交换按键事件，而非仅检查按住状态。
    @WrapOperation(
            method="handleKeybinds",
            at=@At(value="INVOKE",target="Lnet/minecraft/client/KeyMapping;consumeClick()Z"),
            require=1
    )
    private boolean ddstweak$silentAutoEatGuardSwap(KeyMapping key,Operation<Boolean> original){
        Minecraft minecraft=(Minecraft)(Object)this;
        boolean clicked=original.call(key);
        return SilentAutoEat.filterWorldSwapClick(minecraft,key==minecraft.options.keySwapOffhand,clicked);
    }

    @WrapOperation(
            method="handleKeybinds",
            at=@At(value="INVOKE",target="Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;releaseUsingItem(Lnet/minecraft/world/entity/player/Player;)V"),
            require=0
    )
    private void ddstweak$silentAutoEatKeepUsing(MultiPlayerGameMode gameMode,Player player,Operation<Void> original){
        if(!(player instanceof LocalPlayer)||!SilentAutoEat.ownsUse((LocalPlayer)player))
            original.call(gameMode,player);
    }
}
