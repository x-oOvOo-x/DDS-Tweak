package ddstweak.integration.printer;
//#if MC >= 12100

import ddstweak.config.Configs;
import ddstweak.feature.materialsupply.MaterialSupplyRetryPolicy;
import ddstweak.feature.materialsupply.MaterialSupplySmsClient;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Predicate;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Optional BiliXWhite Printer stock adapter. The Printer's provider chain runs
 * first; DDS SMS is used only after it reports a material-unavailable result.
 * 打印机原生库存提供器优先；仅在返回缺料结果且原生取货空闲时请求 SMS。
 */
public final class MaterialSupplyPrinterCompat {
    private static final Logger LOGGER=LogManager.getLogger("DDS Tweak Material Supply");
    private static boolean inspected,available,prepareHookLogged;
    private static Method currentRuntime,hasPendingMaterialRequest,runtimeInventorySwitchGuard;
    private static Method inventorySwitchWaiting;
    private static long lastTraceNanos,lastShortageAttemptNanos;
    private static String lastTraceKey="",lastShortageItem="";

    private MaterialSupplyPrinterCompat(){}

    private static void inspect(){
        if(inspected)return;
        inspected=true;
        try{
            Class<?> access=Class.forName(
                    "me.aleksilassila.litematica.printer.runtime.RuntimeAccess");
            Class<?> runtime=Class.forName(
                    "me.aleksilassila.litematica.printer.runtime.PrinterRuntime");
            Class<?> guard=Class.forName(
                    "me.aleksilassila.litematica.printer.utils.InventorySwitchGuard");
            currentRuntime=access.getMethod("currentOrNull");
            hasPendingMaterialRequest=runtime.getMethod("hasPendingMaterialRequest");
            runtimeInventorySwitchGuard=runtime.getMethod("inventorySwitchGuard");
            inventorySwitchWaiting=guard.getMethod("isWaiting");
            available=true;
        }catch(ReflectiveOperationException|SecurityException|LinkageError ignored){
            available=false;
        }
    }

    public static void onPrepareEntered(Object plan,Item boxedFallback){
        if(prepareHookLogged||!LOGGER.isDebugEnabled())return;
        prepareHookLogged=true;
        LOGGER.debug("[DT/SMS] printer_prepare_hook_active target={} preferred={} required={} predicate={} warehouse={}",
                targetPos(plan),itemId(boxedFallback),itemIds(requiredItems(plan)),
                requiredStackPredicate(plan)!=null,warehousePlace(plan));
    }

    public static void onPrepareResult(Object plan,Item boxedFallback,Object result){
        if(!Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue())return;
        String event=resultEvent(result);
        if(!"MATERIAL_UNAVAILABLE".equals(event)&&!LOGGER.isDebugEnabled())return;
        if("unknown".equals(event)||"null".equals(event))return;
        String nativeState="not_checked";
        String printerReason="not_checked";
        if("MATERIAL_UNAVAILABLE".equals(event)){
            nativeState=nativeStateReason();
            printerReason=printerStatusReason(plan);
        }
        BlockPos target=targetPos(plan);
        if(LOGGER.isDebugEnabled())trace("prepare_result_"+event,target,
                "preferred="+itemId(boxedFallback)+" required="+itemIds(requiredItems(plan))
                        +" native="+nativeState+" printerReason="+printerReason+" result="+result);

        // MATERIAL_UNAVAILABLE also covers reserve-limit and retrieval-wait states.
        // Missing stock and reserve-limit top-ups may request SMS; retrieval waits may not.
        // 真正缺料和保留数量补货可以请求 SMS；等待原生取货时不重复请求。
        if(MaterialSupplyRetryPolicy.shouldRequestPrinterShortage(
                event,printerReason,boxedFallback!=null,"idle".equals(nativeState))){
            requestMissingMaterial(plan,target);
        }else if("MATERIAL_UNAVAILABLE".equals(event)){
            trace("skip_non_requestable_state",target,printerReason);
        }
    }

    private static void requestMissingMaterial(Object plan,BlockPos target){
        if(target==null){
            trace("target_unavailable",null,null);
            return;
        }
        if(warehousePlace(plan)){
            trace("warehouse_placement",target,null);
            return;
        }
        LocalPlayer player=player(plan);
        if(player==null||player.getAbilities().instabuild||player.isSpectator()){
            trace("invalid_player_or_mode",target,null);
            return;
        }

        Predicate<ItemStack> predicate=requiredStackPredicate(plan);
        ItemStack candidate=predicate==null
                ?firstBlockStack(plan)
                :matchingBlockStack(plan,predicate,requiredCreativeStack(plan));
        if(candidate.isEmpty()){
            trace("no_supported_matching_block_stack",target,null);
            return;
        }

        String id=itemId(candidate.getItem());
        long now=System.nanoTime();
        if(id.equals(lastShortageItem)&&now-lastShortageAttemptNanos<500_000_000L)return;
        if(!canRequest(target))return;
        lastShortageItem=id;
        lastShortageAttemptNanos=now;
        trace("prepare_shortage_handoff",target,id);
        MaterialSupplySmsClient.onPrinterShortage(target,candidate);
    }

    private static String printerStatusReason(Object plan){
        Object executor=invokeNoArg(plan,"executor");
        if(executor==null)return "unavailable";
        try{
            Field statsField=executor.getClass().getDeclaredField("hudStats");
            statsField.setAccessible(true);
            Object stats=statsField.get(executor);
            if(stats==null)return "unavailable";
            Class<?> modeType=Class.forName(
                    "me.aleksilassila.litematica.printer.handler.HudStatsManager$Mode");
            Object printMode=null;
            for(Object value:modeType.getEnumConstants()){
                if("PRINT".equals(String.valueOf(value))){
                    printMode=value;
                    break;
                }
            }
            if(printMode==null)return "unavailable";
            Object snapshot=stats.getClass().getMethod("snapshot",modeType).invoke(stats,printMode);
            Object reason=invokeNoArg(snapshot,"lastReason");
            return reason instanceof String?(String)reason:"unknown";
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){
            return "unavailable";
        }
    }

    private static String nativeStateReason(){
        inspect();
        if(!available)return "runtime_unavailable";
        String busy=nativeSourceBusyReason();
        return busy==null?"idle":busy;
    }

    private static String resultEvent(Object result){
        if(result==null)return "null";
        try{
            Method accessor=result.getClass().getDeclaredMethod("taskEvent");
            accessor.setAccessible(true);
            return String.valueOf(accessor.invoke(result));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){
            return "unknown";
        }
    }

    private static String itemId(Item item){
        return item==null?"none":
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
    }

    private static String itemIds(Item[] items){
        if(items==null||items.length==0)return "none";
        StringBuilder result=new StringBuilder();
        for(Item item:items){
            if(result.length()>0)result.append(',');
            result.append(itemId(item));
        }
        return result.toString();
    }

    private static ItemStack firstBlockStack(Object plan){
        Item[] choices=requiredItems(plan);
        if(choices==null)return ItemStack.EMPTY;
        for(Item item:choices){
            if(item instanceof BlockItem)return new ItemStack(item,1);
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack matchingBlockStack(Object plan,Predicate<ItemStack> predicate,
                                                ItemStack creativeFallback){
        if(matchesSupportedBlockStack(creativeFallback,predicate)){
            ItemStack candidate=creativeFallback.copy();
            candidate.setCount(1);
            return candidate;
        }
        Item[] choices=requiredItems(plan);
        if(choices==null)return ItemStack.EMPTY;
        for(Item item:choices){
            if(!(item instanceof BlockItem))continue;
            ItemStack candidate=new ItemStack(item,1);
            if(matchesSupportedBlockStack(candidate,predicate))return candidate;
        }
        return ItemStack.EMPTY;
    }

    private static boolean matchesSupportedBlockStack(ItemStack stack,Predicate<ItemStack> predicate){
        if(stack==null||stack.isEmpty()||!(stack.getItem() instanceof BlockItem))return false;
        ItemStack candidate=stack.copy();
        candidate.setCount(1);
        // SMS carries item identity, not arbitrary stack components; reject variants it cannot reproduce.
        // SMS 仅传递物品类型，不传递任意堆叠组件；无法还原的变体不发起补货。
        if(!ItemStack.matches(candidate,new ItemStack(candidate.getItem(),1)))return false;
        try{
            return predicate.test(candidate);
        }catch(RuntimeException ignored){
            return false;
        }
    }

    private static Item[] requiredItems(Object plan){
        Object value=invokeNoArg(plan,"requiredItems");
        return value instanceof Item[]?(Item[])value:null;
    }

    @SuppressWarnings("unchecked")
    private static Predicate<ItemStack> requiredStackPredicate(Object plan){
        Object value=invokeNoArg(plan,"requiredStackPredicate");
        return value instanceof Predicate<?>?(Predicate<ItemStack>)value:null;
    }

    private static ItemStack requiredCreativeStack(Object plan){
        Object action=invokeNoArg(plan,"action");
        Object value=invokeNoArg(action,"getRequiredCreativeStack");
        return value instanceof ItemStack?(ItemStack)value:ItemStack.EMPTY;
    }

    private static LocalPlayer player(Object plan){
        Object value=invokeNoArg(plan,"player");
        return value instanceof LocalPlayer?(LocalPlayer)value:null;
    }

    private static boolean warehousePlace(Object plan){
        return Boolean.TRUE.equals(invokeNoArg(plan,"warehousePlace"));
    }

    private static Object invokeNoArg(Object target,String name){
        if(target==null)return null;
        try{
            Method accessor;
            try{
                accessor=target.getClass().getMethod(name);
            }catch(NoSuchMethodException ignored){
                accessor=target.getClass().getDeclaredMethod(name);
            }
            accessor.setAccessible(true);
            return accessor.invoke(target);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){
            return null;
        }
    }

    private static boolean canRequest(BlockPos target){
        inspect();
        if(!available){
            trace("printer_runtime_unavailable",target,null);
            return false;
        }
        String busyReason=nativeSourceBusyReason();
        if(busyReason!=null){
            trace("native_"+busyReason,target,null);
            return false;
        }
        trace("native_ready",target,null);
        return true;
    }

    private static BlockPos targetPos(Object plan){
        Object direct=invokeNoArg(plan,"blockPos");
        if(direct instanceof BlockPos)return (BlockPos)direct;
        Object context=invokeNoArg(plan,"context");
        if(context==null)return null;
        try{
            Field position=context.getClass().getDeclaredField("blockPos");
            position.setAccessible(true);
            return (BlockPos)position.get(context);
        }catch(ReflectiveOperationException|SecurityException|LinkageError ignored){
            return null;
        }
    }

    private static String nativeSourceBusyReason(){
        try{
            Object runtime=currentRuntime.invoke(null);
            if(runtime==null)return "runtime_unavailable";
            if(Boolean.TRUE.equals(hasPendingMaterialRequest.invoke(runtime)))
                return "native_provider_pending";
            Object guard=runtimeInventorySwitchGuard.invoke(runtime);
            if(guard==null)return "inventory_guard_unavailable";
            if(Boolean.TRUE.equals(inventorySwitchWaiting.invoke(guard)))
                return "inventory_switch_pending";
            return null;
        }catch(ReflectiveOperationException|RuntimeException ignored){
            return "native_state_unavailable";
        }
    }

    private static void trace(String reason,BlockPos target,String item){
        if(!LOGGER.isDebugEnabled())return;
        String key=reason+"|"+item;
        long now=System.nanoTime();
        if(key.equals(lastTraceKey)&&now-lastTraceNanos<1_000_000_000L)return;
        lastTraceKey=key;
        lastTraceNanos=now;
        LOGGER.debug("[DT/SMS] printer_diagnostic event={} target={} item={}",
                reason,target,item);
    }
}
//#else
//$$ public final class MaterialSupplyPrinterCompat {}
//#endif
