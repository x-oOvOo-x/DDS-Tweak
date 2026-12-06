package ddstweak.mixin.integration.litematica;

import ddstweak.feature.litematicareplace.runtime.ReplacementFeedback;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fi.dy.masa.litematica.data.EntityDataManager", remap = false)
public abstract class EntityDataManagerMixin {
    @Inject(method = "onClientTick", at = @At("TAIL"), remap = false)
    private void ddstweak$tickReplacementFeedback(Minecraft mc, CallbackInfo ci) {
        ReplacementFeedback.tick(mc);
    }

    @Inject(method = "reset", at = @At("HEAD"), remap = false)
    private void ddstweak$resetReplacementFeedback(boolean isLogout, CallbackInfo ci) {
        ReplacementFeedback.reset();
    }
}
