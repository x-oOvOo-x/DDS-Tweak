package ddstweak.mixin.feature.portals;

//#if MC >= 11404 && MC < 12105
//$$ import java.util.List;
//$$ import net.minecraft.client.renderer.block.model.BlockElement;
//$$ import net.minecraft.client.renderer.block.model.BlockModel;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.Mutable;
//$$ import org.spongepowered.asm.mixin.gen.Accessor;
//$$
//$$ /**
//$$  * Access only the model's own elements, never inherited parent geometry.
//$$  * 仅访问模型自身元素，不修改继承的父模型几何。
//$$  */
//$$ @Mixin(BlockModel.class)
//$$ public interface LegacyPortalBlockModelAccessor {
//$$     @Accessor("elements")
//$$     List<BlockElement> ddstweak$getElements();
//$$
//$$     @Mutable
//$$     @Accessor("elements")
//$$     void ddstweak$setElements(List<BlockElement> elements);
//$$ }
//#endif
