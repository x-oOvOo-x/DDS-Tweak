package ddstweak.feature.clickthrough;

import ddstweak.config.Configs;
import ddstweak.config.Hotkeys;
import fi.dy.masa.malilib.config.IConfigOptionListEntry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
//#if MC >= 12001
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
//#endif
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Chooses the target hit result after Click Through eligibility checks.
 * 通过穿透资格检查后确定最终交互目标。
 */
public final class ClickThroughTargetResolver {
    private ClickThroughTargetResolver(){}

    public static HitResult resolve(HitResult original,LocalPlayer player,ClientLevel level){
        if(!enabled(original,player,level)||player.isShiftKeyDown())return original;
        // Only frame targets opt into the modifier; ordinary block clicks keep their original routing.
        // 仅展示框响应前景修饰键，其他方块保持原穿透规则。
        if(Hotkeys.CLICK_THROUGH_FOREGROUND.getKeybind().isKeybindHeld()
                &&isFrameTarget(original,level))return original;

        if(original.getType()==HitResult.Type.ENTITY&&original instanceof EntityHitResult){
            EntityHitResult entityHit=(EntityHitResult)original;
            if(entityHit.getEntity() instanceof ItemFrame){
                ItemFrame frame=(ItemFrame)entityHit.getEntity();
                Direction side=frame.getDirection();
                if(!ClickThroughGeometry.isFrontFace(
                        frame.getBoundingBox().inflate(frame.getPickRadius()),entityHit.getLocation(),side))
                    return original;
                //#if MC >= 11600
                BlockPos support=frame.blockPosition().relative(side.getOpposite());
                //#else
                //$$ BlockPos support=frame.getCommandSenderBlockPosition().relative(side.getOpposite());
                //#endif
                BlockHitResult redirected=ClickThroughGeometry.supportHit(
                        level,player,entityHit.getLocation(),support,side);
                if(redirected!=null&&(clickThroughMode()==ClickThroughMode.ALWAYS
                        ||ClickThroughSupportPolicy.canClickThrough(level,player,redirected)))return redirected;
            }
        }

        if(original.getType()!=HitResult.Type.BLOCK||!(original instanceof BlockHitResult))return original;

        BlockHitResult hit=(BlockHitResult)original;
        BlockPos pos=hit.getBlockPos();
        BlockState state=level.getBlockState(pos);
        Block block=state.getBlock();

        //#if MC >= 12001
        // Fast Item Frames registers frames as blocks rather than ItemFrame entities.
        // Fast Item Frames 将展示框注册为方块，而非原版 ItemFrame 实体。
        if(isFastItemFrame(block)&&state.hasProperty(BlockStateProperties.FACING)){
            Direction side=state.getValue(BlockStateProperties.FACING);
            if(hit.getDirection()!=side)return original;
            BlockHitResult redirected=ClickThroughGeometry.supportHit(
                    level,player,hit.getLocation(),pos.relative(side.getOpposite()),side);
            if(redirected!=null&&(clickThroughMode()==ClickThroughMode.ALWAYS
                    ||ClickThroughSupportPolicy.canClickThrough(level,player,redirected)))return redirected;
            return original;
        }
        //#endif

        if(block instanceof WallSignBlock){
            Direction side=state.getValue(WallSignBlock.FACING);
            if(hit.getDirection()!=side
                    ||ClickThroughSignPolicy.shouldKeepTarget(level,player,pos,player.getMainHandItem()))
                return original;
            BlockHitResult redirected=ClickThroughGeometry.supportHit(
                    level,player,hit.getLocation(),pos.relative(side.getOpposite()),side);
            return redirected!=null&&ClickThroughSupportPolicy.canClickThrough(level,player,redirected)
                    ?redirected:original;
        }

        // Wall banners retain their established click-through contract.
        if(block instanceof WallBannerBlock){
            Direction side=state.getValue(WallBannerBlock.FACING);
            return blockHit(hit.getLocation(),pos.relative(side.getOpposite()),side);
        }
        return original;
    }

    private static boolean isFrameTarget(HitResult hit,ClientLevel level){
        if(hit instanceof EntityHitResult)
            return ((EntityHitResult)hit).getEntity() instanceof ItemFrame;
        //#if MC >= 12001
        if(hit instanceof BlockHitResult)
            return isFastItemFrame(level.getBlockState(((BlockHitResult)hit).getBlockPos()).getBlock());
        //#endif
        return false;
    }

    //#if MC >= 12001
    private static boolean isFastItemFrame(Block block){
        String id=BuiltInRegistries.BLOCK.getKey(block).toString();
        return "fastitemframes:item_frame".equals(id)
                ||"fastitemframes:glow_item_frame".equals(id);
    }
    //#endif

    private static boolean enabled(HitResult original,LocalPlayer player,ClientLevel level){
        return Configs.Tweaks.CLICK_THROUGH.getBooleanValue()&&original!=null&&player!=null&&level!=null;
    }

    private static ClickThroughMode clickThroughMode(){
        IConfigOptionListEntry value=Configs.Tweaks.CLICK_THROUGH_MODE.getOptionListValue();
        return value instanceof ClickThroughMode?(ClickThroughMode)value:ClickThroughMode.SMART;
    }

    private static BlockHitResult blockHit(Vec3 location,BlockPos pos,Direction side){
        double x=location.x,y=location.y,z=location.z;
        if(side==Direction.EAST)x=pos.getX()+1.0D;
        else if(side==Direction.WEST)x=pos.getX();
        else if(side==Direction.UP)y=pos.getY()+1.0D;
        else if(side==Direction.DOWN)y=pos.getY();
        else if(side==Direction.SOUTH)z=pos.getZ()+1.0D;
        else if(side==Direction.NORTH)z=pos.getZ();
        return new BlockHitResult(new Vec3(x,y,z),side,pos,false);
    }
}
