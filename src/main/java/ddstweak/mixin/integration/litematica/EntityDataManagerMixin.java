package ddstweak.mixin.integration.litematica;

import ddstweak.feature.litematicareplace.runtime.ReplacementFeedback;
import ddstweak.integration.dds.schematicinventory.LitematicaInventoryQueryProvider;
import fi.dy.masa.malilib.util.data.tag.CompoundData;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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
        LitematicaInventoryQueryProvider.stop();
    }

    @Inject(method = "requestServuxBlockEntityData", at = @At("HEAD"), remap = false)
    private void ddstweak$trackServuxInventoryRequest(BlockPos pos, CallbackInfo ci) {
        LitematicaInventoryQueryProvider.onServuxRequest(pos);
    }

    @Inject(method = "requestQueryBlockEntity", at = @At("HEAD"), remap = false)
    private void ddstweak$trackVanillaInventoryRequest(BlockPos pos, CallbackInfo ci) {
        LitematicaInventoryQueryProvider.onVanillaQueryRequest(pos);
    }

    @Inject(method = "handleBlockEntityData(Lnet/minecraft/core/BlockPos;Lfi/dy/masa/malilib/util/data/tag/CompoundData;)Lnet/minecraft/world/level/block/entity/BlockEntity;",
            at = @At("RETURN"), remap = true)
    private void ddstweak$captureInventoryResponse(BlockPos pos, CompoundData data,
                                                   CallbackInfoReturnable<BlockEntity> cir) {
        LitematicaInventoryQueryProvider.onBlockEntityData(
                pos, data != null && data.containsLenient("Items"), cir.getReturnValue());
    }

}
