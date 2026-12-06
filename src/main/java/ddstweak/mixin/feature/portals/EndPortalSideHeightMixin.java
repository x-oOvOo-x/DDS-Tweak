package ddstweak.mixin.feature.portals;

//#if MC >= 11502 && MC <= 12111
import ddstweak.feature.portals.PortalSideRenderingFeature;
//#if MC >= 12109
import net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer;
//#else
//$$ import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
//$$ import net.minecraft.world.level.block.Blocks;
//#endif
import net.minecraft.client.renderer.blockentity.TheEndPortalRenderer;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * Joins the added vertical faces to the vanilla End Portal surface heights.
 * 将新增侧面的上下边缘对齐原版末地传送门表面。
 */
//#if MC >= 12109
@Mixin(AbstractEndPortalRenderer.class)
//#else
//$$ @Mixin(TheEndPortalRenderer.class)
//#endif
public abstract class EndPortalSideHeightMixin {
    //#if MC >= 11701
    @Shadow protected abstract float getOffsetUp();
    @Shadow protected abstract float getOffsetDown();
    //#else
    //$$ @Shadow protected abstract float getOffset();
    //#endif

    //#if MC >= 12109
    @ModifyArgs(method = "renderCube", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/AbstractEndPortalRenderer;renderFace(Ljava/util/EnumSet;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/vertex/VertexConsumer;FFFFFFFFLnet/minecraft/core/Direction;)V"))
    //#elseif MC >= 11904
    //$$ @ModifyArgs(method = "renderCube", at = @At(value = "INVOKE",
    //$$         target = "Lnet/minecraft/client/renderer/blockentity/TheEndPortalRenderer;renderFace(Lnet/minecraft/world/level/block/entity/TheEndPortalBlockEntity;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/vertex/VertexConsumer;FFFFFFFFLnet/minecraft/core/Direction;)V"))
    //#elseif MC >= 11701
    //$$ @ModifyArgs(method = "renderCube", at = @At(value = "INVOKE",
    //$$         target = "Lnet/minecraft/client/renderer/blockentity/TheEndPortalRenderer;renderFace(Lnet/minecraft/world/level/block/entity/TheEndPortalBlockEntity;Lcom/mojang/math/Matrix4f;Lcom/mojang/blaze3d/vertex/VertexConsumer;FFFFFFFFLnet/minecraft/core/Direction;)V"))
    //#else
    //$$ @ModifyArgs(method = "renderCube", at = @At(value = "INVOKE",
    //$$         target = "Lnet/minecraft/client/renderer/blockentity/TheEndPortalRenderer;renderFace(Lnet/minecraft/world/level/block/entity/TheEndPortalBlockEntity;Lcom/mojang/math/Matrix4f;Lcom/mojang/blaze3d/vertex/VertexConsumer;FFFFFFFFFFFLnet/minecraft/core/Direction;)V"))
    //#endif
    private void ddstweak$alignPortalSides(Args args) {
        if (!PortalSideRenderingFeature.isEndPortalSideRenderingEnabled()) return;
        //#if MC >= 12109
        if (!((Object)this instanceof TheEndPortalRenderer)) return;
        //#else
        //$$ TheEndPortalBlockEntity portal = args.get(0);
        //$$ if (portal.getBlockState().getBlock() != Blocks.END_PORTAL) return;
        //#endif
        //#if MC >= 11701
        Direction direction = args.get(11);
        //#else
        //$$ Direction direction = args.get(14);
        //#endif
        if (direction.getAxis() == Direction.Axis.Y) return;

        float first = args.get(5);
        float second = args.get(6);
        //#if MC >= 11701
        args.set(5, first == 0.0F ? getOffsetDown() : first == 1.0F ? getOffsetUp() : first);
        args.set(6, second == 0.0F ? getOffsetDown() : second == 1.0F ? getOffsetUp() : second);
        //#else
        //$$ args.set(5, first == 1.0F ? getOffset() : first);
        //$$ args.set(6, second == 1.0F ? getOffset() : second);
        //#endif
    }
}
//#endif
