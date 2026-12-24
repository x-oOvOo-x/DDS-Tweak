package ddstweak.feature.materialsupply;
//#if MC >= 12100

import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Optional Litematica gaze probe. No direct Litematica dependency; unsupported
 * method signatures fail closed without repeatedly attempting reflection.
 */
final class MaterialSupplyGazePrefetch {
    static final class Target {
        final BlockPos pos;
        final ItemStack item;
        Target(BlockPos pos,ItemStack item){this.pos=pos;this.item=item;}
    }

    private static boolean unavailable,pickUnavailable;
    private static boolean checkedNativePositionCache;
    private static Method trace,schematic,cacheInstance,buildItem,pick,validRange,positionCached;
    private static long lastTarget;
    private static int stableTicks;

    private MaterialSupplyGazePrefetch(){}

    static Target find(Minecraft mc){
        return find(mc,false);
    }

    static Target find(Minecraft mc,boolean nativeHold){
        return find(mc,nativeHold,false);
    }

    private static Target find(Minecraft mc,boolean nativeHold,boolean ignoreRecentCache){
        if(unavailable||mc==null||mc.player==null||mc.level==null)return null;
        try{
            if(trace==null){
                Class<?> ray=Class.forName("fi.dy.masa.litematica.util.RayTraceUtils");
                Class<?> world=Class.forName("fi.dy.masa.litematica.world.SchematicWorldHandler");
                Class<?> materials=Class.forName("fi.dy.masa.litematica.materials.MaterialCache");
                trace=ray.getMethod("getSchematicWorldTraceIfClosestNoFluids",
                        Level.class,Entity.class,double.class);
                schematic=world.getMethod("getSchematicWorld");
                cacheInstance=materials.getMethod("getInstance");
                buildItem=materials.getMethod("getRequiredBuildItemForState",BlockState.class);
                try{
                    Class<?> nativeWorld=Class.forName("fi.dy.masa.litematica.util.WorldUtils");
                    validRange=nativeWorld.getMethod("getValidBlockRange",Minecraft.class);
                }catch(NoSuchMethodException ignored){
                    // Older Litematica build: retain the conservative 3-block probe.
                }
            }
            Object source=schematic.invoke(null);
            if(!(source instanceof Level)){
                stableTicks=0;
                return null;
            }
            double range=3.0;
            if(validRange!=null){
                Object value=validRange.invoke(null,mc);
                if(value instanceof Number)
                    range=MaterialSupplyRetryPolicy.validGazeReach(
                            ((Number)value).doubleValue(),range);
            }
            Object hit=trace.invoke(null,mc.level,mc.player,range);
            if(!(hit instanceof BlockPos)){
                stableTicks=0;
                return null;
            }
            BlockPos pos=(BlockPos)hit;
            if(!ignoreRecentCache&&recentlyHandledByLitematica(pos)){
                // Native Easy Place already sent a placement packet for this
                // position. Client-side block state can lag behind the packet,
                // so a second gaze withdrawal here becomes an orphan item
                // after the final projected block is placed.
                stableTicks=0;
                return null;
            }
            BlockState desired=((Level)source).getBlockState(pos);
            BlockState current=mc.level.getBlockState(pos);
            if(desired.isAir()||!MaterialSupplyRetryPolicy.shouldPrefetchPosition(
                    false,desired.equals(current),!current.canBeReplaced())){
                stableTicks=0;
                return null;
            }
            // Passive gaze requires two stable samples to prevent accidental
            // withdrawals. During an already-held Easy Place activation, the
            // first valid target is intentional: do not lose another tick
            // every time the player advances to the next schematic block.
            if(lastTarget!=pos.asLong()){
                lastTarget=pos.asLong();
                stableTicks=1;
            }else stableTicks=Math.min(2,stableTicks+1);
            if(!MaterialSupplyRetryPolicy.gazeReady(stableTicks,nativeHold))
                return null;
            Object required=buildItem.invoke(cacheInstance.invoke(null),desired);
            return required instanceof ItemStack&&!((ItemStack)required).isEmpty()
                    ?new Target(pos,(ItemStack)required):null;
        }catch(ReflectiveOperationException|LinkageError|SecurityException error){
            unavailable=true;
            return null;
        }
    }

    /**
     * The native 26.3 legacy Easy Place path caches successful use targets
     * before sending the placement packet. This 2-second cache is a stronger
     * "already attempted" signal than the delayed client world block update.
     * If an optional Litematica API is absent, retain the previous behavior
     * rather than hard-failing other Minecraft versions.
     */
    private static boolean recentlyHandledByLitematica(BlockPos pos){
        if(!checkedNativePositionCache){
            checkedNativePositionCache=true;
            try{
                Class<?> type=Class.forName("fi.dy.masa.litematica.util.EasyPlaceUtils");
                positionCached=type.getDeclaredMethod("easyPlaceIsPositionCached",BlockPos.class);
                positionCached.setAccessible(true);
            }catch(ReflectiveOperationException|SecurityException|LinkageError ignored){
                positionCached=null;
            }
        }
        if(positionCached==null)return false;
        try{
            return Boolean.TRUE.equals(positionCached.invoke(null,pos));
        }catch(ReflectiveOperationException|SecurityException|LinkageError ignored){
            positionCached=null;
            return false;
        }
    }

    /**
     * Select the delivered loose stack only; no placement packet or extra SMS request.
     * Requires the player to still be aiming at the same material that arrived.
     * Reflective lookup keeps optional Litematica integration fail-closed.
     */
    static void pickIfAimed(Minecraft mc,ItemStack arrived,boolean nativeHold){
        if(pickUnavailable||mc==null||mc.player==null||arrived==null||arrived.isEmpty())return;
        Target gaze=find(mc,nativeHold,true);
        if(gaze==null||gaze.item.getItem()!=arrived.getItem()
                ||mc.player.getMainHandItem().getItem()==arrived.getItem()
                ||mc.player.getOffhandItem().getItem()==arrived.getItem()
                ||mc.player.getInventory().findSlotMatchingItem(arrived)<0)return;
        try{
            if(pick==null){
                Class<?> type=Class.forName("fi.dy.masa.litematica.util.InventoryUtils");
                pick=type.getMethod("setPickedItemToHand",ItemStack.class,Minecraft.class);
            }
            // Select only the confirmed loose stack delivered by SMS. Do not
            // invoke Litematica's broader shulker-box fallback picker.
            pick.invoke(null,arrived,mc);
        }catch(ReflectiveOperationException|SecurityException|LinkageError error){
            pickUnavailable=true; // Leave the normal right-click pick available.
        }
    }

    static void reset(){lastTarget=0L;stableTicks=0;}
}
//#else
//$$ final class MaterialSupplyGazePrefetch {}
//#endif
