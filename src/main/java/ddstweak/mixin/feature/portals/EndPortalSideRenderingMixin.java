package ddstweak.mixin.feature.portals;

import ddstweak.feature.portals.PortalSideRenderingFeature;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends only exposed side and underside faces of an actual End Portal.
 * 仅为真实末地门补充未被遮挡的侧面和底面。
 */
@Mixin(TheEndPortalBlockEntity.class)
public abstract class EndPortalSideRenderingMixin {
    @Inject(method = "shouldRenderFace", at = @At("HEAD"), cancellable = true)
    private void ddstweak$renderPortalSide(Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (direction == Direction.UP
                || !PortalSideRenderingFeature.isEndPortalSideRenderingEnabled()) return;
        TheEndPortalBlockEntity portal = (TheEndPortalBlockEntity)(Object)this;
        //#if MC >= 11701
        if (!portal.getBlockState().is(Blocks.END_PORTAL)) return;
        //#else
        //$$ if (portal.getBlockState().getBlock() != Blocks.END_PORTAL) return;
        //#endif
        Level level = portal.getLevel();
        if (level == null) return;
        net.minecraft.core.BlockPos neighborPos = portal.getBlockPos().relative(direction);
        BlockState neighbor = level.getBlockState(neighborPos);
        boolean adjacentEndPortal;
        boolean adjacentSolidRender;
        //#if MC >= 12102
        adjacentEndPortal = neighbor.is(Blocks.END_PORTAL);
        adjacentSolidRender = neighbor.isSolidRender();
        //#elseif MC >= 11701
        //$$ adjacentEndPortal = neighbor.is(Blocks.END_PORTAL);
        //$$ adjacentSolidRender = neighbor.isSolidRender(level, neighborPos);
        //#else
        //$$ adjacentEndPortal = neighbor.getBlock() == Blocks.END_PORTAL;
        //$$ adjacentSolidRender = neighbor.isSolidRender(level, neighborPos);
        //#endif
        cir.setReturnValue(PortalSideRenderingFeature.shouldRenderExposedEndPortalFace(
                direction, adjacentEndPortal, adjacentSolidRender));
    }
}
