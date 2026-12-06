package ddstweak.mixin.feature.silentautoeat;

import ddstweak.feature.silentautoeat.SilentAutoEat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observes actual vanilla completion and termination, without changing either. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityUseMixin {
    @Unique private boolean ddstweak$finishingAutoEat;

    @Inject(method="completeUsingItem",at=@At("HEAD"))
    private void ddstweak$beforeAutoEatFinish(CallbackInfo ci){
        ddstweak$finishingAutoEat=(Object)this instanceof LocalPlayer
                &&SilentAutoEat.beforeVanillaUseFinish((LocalPlayer)(Object)this);
    }

    @Inject(method="completeUsingItem",at=@At("RETURN"))
    private void ddstweak$afterAutoEatFinish(CallbackInfo ci){
        if(!ddstweak$finishingAutoEat)return;
        ddstweak$finishingAutoEat=false;
        SilentAutoEat.afterVanillaUseFinish((LocalPlayer)(Object)this);
    }

    @Inject(method="stopUsingItem",at=@At("HEAD"))
    private void ddstweak$observeAutoEatStop(CallbackInfo ci){
        if((Object)this instanceof LocalPlayer)
            SilentAutoEat.onVanillaUseStopped((LocalPlayer)(Object)this);
    }
}
