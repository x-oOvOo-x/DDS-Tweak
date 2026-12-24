package ddstweak.mixin.integration.schematicinventory;

import ddstweak.integration.dds.schematicinventory.SchematicInventoryMenuObservation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMenuObservationMixin {
    @Inject(method = "initMenu", at = @At("HEAD"))
    private void dds$captureOpening(AbstractContainerMenu menu, CallbackInfo ci) {
        SchematicInventoryMenuObservation.captureOpening((ServerPlayer) (Object) this, menu);
    }
}
