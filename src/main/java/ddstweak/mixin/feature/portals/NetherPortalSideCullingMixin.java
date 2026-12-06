package ddstweak.mixin.feature.portals;

import ddstweak.feature.portals.NetherPortalModelLoading;
import ddstweak.feature.portals.PortalSideRenderingFeature;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
//#if MC >= 11600
import net.minecraft.world.level.block.state.BlockBehaviour;
//#else
//$$ import net.minecraft.world.level.block.Block;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Removes coincident side quads where adjacent Nether Portal blocks share the
 * same plane. Front/back portal faces are not affected.
 * 移除相邻下界门共享平面上的重合侧面，不影响正反面。
 */
//#if MC >= 11600
@Mixin(BlockBehaviour.class)
//#else
//$$ @Mixin(Block.class)
//#endif
public abstract class NetherPortalSideCullingMixin {
    @Inject(method = "skipRendering", at = @At("HEAD"), cancellable = true)
    private void ddstweak$cullInternalPortalSide(BlockState state, BlockState adjacentState,
            Direction direction, CallbackInfoReturnable<Boolean> cir) {
        //#if MC >= 11701
        if (!state.is(Blocks.NETHER_PORTAL) || !adjacentState.is(Blocks.NETHER_PORTAL)) return;
        //#else
        //$$ if (state.getBlock() != Blocks.NETHER_PORTAL || adjacentState.getBlock() != Blocks.NETHER_PORTAL) return;
        //#endif
        if (!PortalSideRenderingFeature.isNetherPortalSideRenderingEnabled()) return;

        Direction.Axis axis = state.getValue(NetherPortalBlock.AXIS);
        if (axis == adjacentState.getValue(NetherPortalBlock.AXIS)
                && NetherPortalModelLoading.isAddedSide(axis, direction)
                && NetherPortalModelLoading.isAddedSide(axis, direction.getOpposite())) {
            cir.setReturnValue(true);
        }
    }
}
