package ddstweak.mixin.feature.portals;

//#if MC >= 11404 && MC < 11502
import ddstweak.feature.portals.PortalSideRenderingFeature;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.renderer.blockentity.TheEndPortalRenderer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Limits the legacy 1.14.4 End Portal side quads to the vanilla portal top.
 * 1.14.4 旧版渲染器直接提交 BufferBuilder 顶点；只压低真实末地门侧面的上沿。
 */
@Mixin(TheEndPortalRenderer.class)
public abstract class LegacyEndPortalSideHeightMixin {
    @Unique private double ddstweak$baseY;
    @Unique private boolean ddstweak$actualPortal;

    @Shadow protected abstract float getOffset();

    @Inject(method = "render", at = @At("HEAD"))
    private void ddstweak$capturePortalState(TheEndPortalBlockEntity portal,
            double x, double y, double z, float partialTicks, int destroyStage, CallbackInfo ci) {
        ddstweak$baseY = y;
        ddstweak$actualPortal = portal.getBlockState().getBlock() == Blocks.END_PORTAL;
    }

    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/BufferBuilder;vertex(DDD)Lcom/mojang/blaze3d/vertex/BufferBuilder;"))
    private BufferBuilder ddstweak$alignSideVertex(BufferBuilder builder, double x, double y, double z) {
        if (ddstweak$actualPortal && PortalSideRenderingFeature.isEndPortalSideRenderingEnabled()
                && Double.compare(y, ddstweak$baseY + 1.0D) == 0) {
            y = ddstweak$baseY + getOffset();
        }
        return builder.vertex(x, y, z);
    }
}
//#endif
