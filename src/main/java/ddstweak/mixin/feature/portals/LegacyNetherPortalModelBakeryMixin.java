package ddstweak.mixin.feature.portals;

//#if MC >= 11404 && MC < 11904
//$$ import ddstweak.feature.portals.NetherPortalModelLoading;
//$$ import net.minecraft.client.renderer.block.model.BlockModel;
//$$ import net.minecraft.client.resources.model.ModelBakery;
//$$ import net.minecraft.resources.ResourceLocation;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//$$
//$$ /**
//$$  * Patches only the two vanilla Nether Portal models after vanilla loading.
//$$  * 仅在原版模型加载完成后补齐两个下界传送门模型，不占用全局变体提供器。
//$$  */
//$$ @Mixin(ModelBakery.class)
//$$ public abstract class LegacyNetherPortalModelBakeryMixin {
//$$     @Inject(method = "loadBlockModel", at = @At("RETURN"), cancellable = true)
//$$     private void ddstweak$extendPortalModel(ResourceLocation id, CallbackInfoReturnable<BlockModel> cir) {
//$$         BlockModel model = cir.getReturnValue();
//$$         if (model != null) cir.setReturnValue(NetherPortalModelLoading.modifyLegacyModel(id, model));
//$$     }
//$$ }
//#endif
