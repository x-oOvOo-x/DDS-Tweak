package ddstweak.feature.materialsupply;
//#if MC >= 12100

import ddstweak.config.Configs;
import ddstweak.feature.shulkerrestock.RestockPreferencePolicy;
import ddstweak.network.DdsClientNetwork;
import ddstweak.network.DdsClientSessionHooks;
import ddstweak.platform.minecraft.MinecraftCompat;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Client half of the one-item Litematica Easy Place material request.
 * Only a confirmed server withdrawal may trigger one guarded Easy Place retry.
 */
public final class MaterialSupplySmsClient {
    public static final String REQUEST_C2S="material_supply_sms_request_c2s";
    public static final String RESULT_S2C="material_supply_sms_result_s2c";
    public static final String BATCH_REQUEST_C2S="material_supply_sms_batch_request_c2s";
    public static final String BATCH_RESULT_S2C="material_supply_sms_batch_result_s2c";
    private static final Logger LOGGER=LogManager.getLogger("DDS Tweak Material Supply");
    private static final long REQUEST_RETRY_NANOS=75_000_000L;
    private static final long CONTINUE_RETRY_NANOS=100_000_000L;
    private static final long PREFETCH_COOLDOWN_NANOS=1_500_000_000L;
    private static final long REQUEST_TIMEOUT_NANOS=15_000_000_000L;
    private static final long RESPONSE_RETRANSMIT_NANOS=2_000_000_000L;
    private static final int MAX_SILENT_RETRANSMITS=3;
    private static final long FAILURE_NOTICE_INTERVAL_NANOS=1_500_000_000L;
    private static final long PRINTER_NO_MATERIAL_RETRY_NANOS=5_000_000_000L;
    private static final long PRINTER_NO_MATERIAL_NOTICE_NANOS=30_000_000_000L;
    private static final long INVENTORY_SYNC_TIMEOUT_NANOS=2_000_000_000L;
    private static final long PLACEMENT_HAND_SYNC_TIMEOUT_NANOS=4_000_000_000L;
    private static final long HAND_SWAP_TIMEOUT_NANOS=2_000_000_000L;
    private static final int MAX_UNHOOKED_RETRIES=3;
    private static final Map<String,Long> LAST_FAILURE_NOTICE=new HashMap<>();
    private static final Map<String,Long> PRINTER_NO_MATERIAL_RETRY_AFTER=new HashMap<>();
    private static final Map<String,Long> LAST_PRINTER_NO_MATERIAL_NOTICE=new HashMap<>();
    private static final SmartRefillTracker SMART_REFILL_TRACKER=new SmartRefillTracker();

    public enum PlacementPath { POST_REWRITE, LEGACY, EASY_PLACE_FIX, PRINTER, PREFETCH }

    private static boolean initialized,pending,retryWithNewId,pendingSupplyDisabled;
    private static boolean retryingPlacement,retryHookReached,retryPlacementPending,retryWaitingForHand,retryAwaitingHand;
    private static PlacementPath pendingPath=PlacementPath.POST_REWRITE;
    private static PlacementPath retryPath=PlacementPath.POST_REWRITE;
    private static long lastPickTraceNanos,prefetchCooldownUntilNanos;
    private static ItemStack prefetchedItem=ItemStack.EMPTY;
    private static Object prefetchedPlayer,prefetchedLevel;
    private static long printerActivityUntilNanos;
    private static Field takeItOutAutoTake;
    private static boolean takeItOutChecked;
    private static int requestSerial,pendingSerial;
    // Wire coordinates must remain immutable across retransmits with the same
    // request_id. The client-side recovery target can follow later clicks.
    private static long pendingTargetPos,pendingPlacementTargetPos;
    private static long pendingDeadlineNanos,retryRequestAtNanos,pendingLastSendNanos;
    private static long pendingStartedNanos;
    private static int pendingBusyReplies,pendingContinueReplies;
    private static int silentRetransmits;
    private static String pendingItemId,pendingFilterMode,pendingFilterIds,pendingRequestChannel;
    private static int pendingRequested;
    private static SchematicSupplyRefillMode pendingRefillMode=SchematicSupplyRefillMode.SINGLE;

    private static String lastPrinterItem;
    private static ItemStack lastPrinterStack=ItemStack.EMPTY;
    private static int pendingPrinterInventoryCountBefore,lastPrinterInventoryCountBefore;
    private static long printerSyncDeadlineNanos;
    private static long lastPrinterTraceNanos;
    private static String lastPrinterTraceKey="";
    private static boolean pendingAllowTools,pendingAllowNonStackable;
    private static ItemStack pendingStack=ItemStack.EMPTY;
    private static BlockState pendingPlacementBefore;
    private static Object pendingPlayer,pendingLevel;

    private static long retryPlacementTargetPos,retryPlacementAtTick,clientTicks,retryInventoryDeadlineNanos;
    private static long retryHandDeadlineNanos;
    private static int unhookedRetries;
    private static Method legacyEasyPlaceAction;
    private static Object easyPlaceModeOption;
    private static Method easyPlaceModeGetter;
    private static boolean easyPlaceModeLookupAttempted,easyPlaceModeUnavailable;
    private static ItemStack retryPlacementStack=ItemStack.EMPTY;
    private static BlockState retryTargetBefore;
    private static Object retryPlacementPlayer,retryPlacementLevel;

    private MaterialSupplySmsClient(){}

    public static synchronized void initialize(){
        if(initialized)return;
        DdsClientNetwork.registerC2S(REQUEST_C2S);
        DdsClientNetwork.registerS2CHandler(RESULT_S2C,data->onResult(data,false));
        DdsClientNetwork.registerC2S(BATCH_REQUEST_C2S);
        DdsClientNetwork.registerS2CHandler(BATCH_RESULT_S2C,data->onResult(data,true));
        Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.setValueChangeCallback(option->{
            if(!option.getBooleanValue())cancelSupply();
        });
        DdsClientSessionHooks.registerResetHook(MaterialSupplySmsClient::reset);
        initialized=true;
    }

    /**
     * Called after a placement implementation has resolved its schematic target and item.
     * Return true to cancel the current placement while a remote item request is pending.
     */
    public static boolean handlePickResult(BlockPos targetPos,ItemStack requiredStack,boolean handAvailable){
        return handlePickResult(targetPos,requiredStack,handAvailable,PlacementPath.POST_REWRITE);
    }

    public static boolean handlePickResult(BlockPos targetPos,ItemStack requiredStack,
                                            boolean handAvailable,PlacementPath path){
        if(targetPos==null||requiredStack==null||requiredStack.isEmpty())return false;
        if(path==null)path=PlacementPath.POST_REWRITE;
        if(!shouldContinueSchematicSupply(path))return false;

        long now=System.nanoTime();
        if(now-lastPickTraceNanos>=500_000_000L){
            lastPickTraceNanos=now;
            LOGGER.debug("[DT/SMS] pick_hook path={} enabled={} target={} item={} handAvailable={}",
                    path,Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue(),
                    targetPos,MinecraftCompat.itemId(requiredStack),handAvailable);
        }

        if(retryPlacementPending){
            boolean delivered=hasSyncedMaterial();
            boolean nativeHold=isNativeHoldActive(path);
            // The original picker has already run before this hook. Keep the
            // intent intercepted until it has actually selected the item;
            // releasing on inventory delivery alone can lose this held-use tick.
            if(MaterialSupplyRetryPolicy.releaseToNative(handAvailable)){
                clearRetryPlacement();
                return false;
            }
            if(retryPath==PlacementPath.PREFETCH){
                // Only a discrete click needs an automatic one-shot recovery.
                // While holding, Litematica owns the next native use tick.
                if(MaterialSupplyRetryPolicy.promoteGazeClick(
                        sameStackIgnoringCount(requiredStack,retryPlacementStack),
                        nativeHold)){
                    retryPath=path;
                    retryPlacementTargetPos=targetPos.asLong();
                    retryTargetBefore=Minecraft.getInstance().level.getBlockState(targetPos);
                    retryPlacementAtTick=clientTicks+1L;
                }
                return true;
            }
            if(targetPos.asLong()!=retryPlacementTargetPos&&delivered){
                if(MaterialSupplyRetryPolicy.retargetHeldPlacement(
                        sameStackIgnoringCount(requiredStack,retryPlacementStack),nativeHold)){
                    retryPlacementTargetPos=targetPos.asLong();
                    retryTargetBefore=Minecraft.getInstance().level.getBlockState(targetPos);
                    return true;
                }
                clearRetryPlacement();
                return nativeHold;
            }
            if(MaterialSupplyRetryPolicy.retargetForDiscreteClick(
                    sameStackIgnoringCount(requiredStack,retryPlacementStack),
                    path==retryPath,nativeHold,handAvailable)){
                retryPlacementTargetPos=targetPos.asLong();
                retryTargetBefore=Minecraft.getInstance().level.getBlockState(targetPos);
                retryPlacementAtTick=clientTicks+1L;
            }
            return true;
        }

        if(retryingPlacement){
            retryHookReached=true;
            if(path!=retryPath||targetPos.asLong()!=retryPlacementTargetPos
                    ||!sameStackIgnoringCount(requiredStack,retryPlacementStack)){
                show("target_changed");
                return true;
            }
            if(!handAvailable){
                // Material may already be in inventory while Litematica's hotbar
                // pick/swap is still synchronizing. Retry the SAME intent later.
                retryWaitingForHand=true;
                return true;
            }
            return false;
        }

        if(pending&&pendingPath==PlacementPath.PREFETCH&&!handAvailable
                &&sameStackIgnoringCount(requiredStack,pendingStack)){
            // A discrete click adopts the funded prefetch, but must not modify
            // pendingTargetPos: the server fingerprints that immutable payload.
            if(!isNativeHoldActive(path)){
                pendingPath=path;
                pendingPlacementTargetPos=targetPos.asLong();
                pendingPlacementBefore=Minecraft.getInstance().level.getBlockState(targetPos);
            }
            return true;
        }
        if(pending){
            if(MaterialSupplyRetryPolicy.retargetForDiscreteClick(
                    sameStackIgnoringCount(requiredStack,pendingStack),
                    path==pendingPath,isNativeHoldActive(path),handAvailable)){
                // Only the client-side replay follows the most recent click.
                // request_id + wire target_pos stay identical on every resend.
                pendingPlacementTargetPos=targetPos.asLong();
                pendingPlacementBefore=Minecraft.getInstance().level.getBlockState(targetPos);
            }
            // Keep the funding request, but do not block unrelated in-stock clicks.
            return !handAvailable;
        }
        if(handAvailable)return false;
        if(MaterialSupplyRetryPolicy.waitForNativeHeldPick(
                isNativeHoldActive(path),handAvailable,
                hasInventoryMaterial(Minecraft.getInstance(),requiredStack)))return true;
        return startRequest(targetPos,requiredStack,path);
    }

    /**
     * A verified native Printer shortage may request stock; it never asks DT
     * to replay a Printer placement or changes the Printer's native queue.
     * 打印机确认缺料后仅补充背包材料，不接管其原生放置任务。
     */
    public static void onPrinterShortage(BlockPos targetPos,ItemStack requiredStack){
        if(!Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue())return;
        printerActivityUntilNanos=System.nanoTime()+2_000_000_000L;
        String itemId=requiredStack==null||requiredStack.isEmpty()
                ?"none":MinecraftCompat.itemId(requiredStack);
        tracePrinter("shortage_received",targetPos,itemId,"");
        if(targetPos==null||requiredStack==null||requiredStack.isEmpty()){
            tracePrinter("request_blocked",targetPos,itemId,"reason=invalid_requirement");
            return;
        }
        if(pending||retryPlacementPending||retryingPlacement){
            tracePrinter("request_blocked",targetPos,itemId,
                    "reason=client_request_busy pending="+pending
                            +" retryPending="+retryPlacementPending+" retrying="+retryingPlacement);
            return;
        }
        long now=System.nanoTime();
        Long retryAfter=PRINTER_NO_MATERIAL_RETRY_AFTER.get(itemId);
        if(retryAfter!=null&&now<retryAfter){
            tracePrinter("request_blocked",targetPos,itemId,"reason=no_material_cooldown");
            return;
        }
        if(retryAfter!=null)PRINTER_NO_MATERIAL_RETRY_AFTER.remove(itemId);
        if(MaterialSupplyRetryPolicy.suppressPrinterRequest(
                itemId,lastPrinterItem,now,printerSyncDeadlineNanos)){
            tracePrinter("request_blocked",targetPos,itemId,"reason=awaiting_inventory_sync");
            return;
        }
        tracePrinter("sms_handoff",targetPos,itemId,"");
        startRequest(targetPos,requiredStack,PlacementPath.PRINTER);
    }

    private static void tracePrinter(String event,BlockPos target,String item,String detail){
        if(!LOGGER.isDebugEnabled())return;
        String key=event+"|"+item+"|"+detail;
        long now=System.nanoTime();
        if(key.equals(lastPrinterTraceKey)&&now-lastPrinterTraceNanos<1_000_000_000L)return;
        lastPrinterTraceKey=key;
        lastPrinterTraceNanos=now;
        LOGGER.debug("[DT/SMS] printer_{} target={} item={} detail={}",event,target,item,detail);
    }

    private static void tracePrinterBlocked(PlacementPath path,String reason,
                                            BlockPos target,ItemStack requiredStack){
        if(path==PlacementPath.PRINTER)
            tracePrinter("request_blocked",target,
                    requiredStack==null||requiredStack.isEmpty()
                            ?"none":MinecraftCompat.itemId(requiredStack),
                    "reason="+reason);
    }

    private static void clearPrinterDelivery(){
        lastPrinterItem=null;
        lastPrinterStack=ItemStack.EMPTY;
        lastPrinterInventoryCountBefore=0;
        printerSyncDeadlineNanos=0L;
    }

    private static void observePrinterDelivery(LocalPlayer player,long now){
        if(lastPrinterStack.isEmpty())return;
        // Consumption may hide a delivery. Never keep polling past the sync window.
        // 即时消耗可能抵消库存增量，同步窗口结束后必须停止扫描。
        if(!MaterialSupplyRetryPolicy.waitingForPrinterSync(now,printerSyncDeadlineNanos)){
            clearPrinterDelivery();
            return;
        }
        if(player==null)return;
        int current=countInventoryMaterial(player,lastPrinterStack);
        if(MaterialSupplyRetryPolicy.inventoryCountIncreased(lastPrinterInventoryCountBefore,current)){
            LOGGER.debug("[DT/SMS] printer_inventory_synced item={} before={} after={}",
                    lastPrinterItem,lastPrinterInventoryCountBefore,current);
            clearPrinterDelivery();
        }
    }

    private static int countInventoryMaterial(LocalPlayer player,ItemStack stack){
        if(player==null||stack==null||stack.isEmpty())return 0;
        Inventory inventory=player.getInventory();
        int count=0;
        for(int slot=0;slot<inventory.getContainerSize();slot++){
            if(!isMaterialInventorySlot(slot))continue;
            ItemStack current=inventory.getItem(slot);
            if(sameStackIgnoringCount(current,stack))count+=current.getCount();
        }
        return count;
    }

    private static void rememberPrinterMaterial(){
        lastPrinterItem=pendingItemId;
        lastPrinterStack=pendingStack.copy();
        lastPrinterInventoryCountBefore=pendingPrinterInventoryCountBefore;
        long now=System.nanoTime();
        printerSyncDeadlineNanos=now+INVENTORY_SYNC_TIMEOUT_NANOS;
        observePrinterDelivery(Minecraft.getInstance().player,now);
    }

    public static boolean selectionBusy(){
        return pending||retryPlacementPending||retryingPlacement;
    }

    public static void onClientTick(){
        if(!Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue()){
            if(selectionBusy()||!prefetchedItem.isEmpty())cancelSupply();
            return;
        }
        clientTicks++;
        Minecraft mc=Minecraft.getInstance();
        long now=System.nanoTime();
        observePrinterDelivery(mc.player,now);

        // A scheduled retry already has a no-transfer reply. Only an unanswered send needs its ID.
        // 已安排重试说明服务端已确认未扣料，只有仍在等待回执的请求才保留序号。
        if(pending&&pendingPath!=PlacementPath.PRINTER
                &&!shouldContinueSchematicSupply(pendingPath)){
            clearPrefetchedItem();
            if(MaterialSupplyRetryPolicy.awaitingReply(retryRequestAtNanos))pendingSupplyDisabled=true;
            else clearPending();
        }

        if(pending){
            if(!DdsClientNetwork.canSend(pendingRequestChannel)
                    ||mc.player!=pendingPlayer||mc.level!=pendingLevel
                    ||!MaterialSupplyProfileClient.isAcknowledged()){
                if(pendingPath==PlacementPath.PREFETCH)clearPrefetchedItem();
                clearPending();
            }else if(now>=pendingDeadlineNanos){
                boolean gaze=pendingPath==PlacementPath.PREFETCH;
                boolean disabled=pendingSupplyDisabled;
                if(pendingPath==PlacementPath.PRINTER)
                    tracePrinter("request_timeout",BlockPos.of(pendingTargetPos),pendingItemId,
                            "id="+pendingSerial);
                clearPending();
                if(gaze)prefetchCooldownUntilNanos=now+PREFETCH_COOLDOWN_NANOS;
                else if(!disabled)show("timeout");
            }else if(retryRequestAtNanos!=0L&&now>=retryRequestAtNanos){
                retryRequestAtNanos=0L;
                if(retryWithNewId){
                    pendingSerial=nextRequestId();
                    silentRetransmits=0;
                }
                retryWithNewId=false;
                if(!sendPending()){
                    clearPending();
                    show("server_unavailable");
                }
            }else if(MaterialSupplyRetryPolicy.awaitingReply(retryRequestAtNanos)
                    &&pendingLastSendNanos>0L
                    &&now-pendingLastSendNanos>=RESPONSE_RETRANSMIT_NANOS
                    &&silentRetransmits<MAX_SILENT_RETRANSMITS
                    &&!pendingSupplyDisabled){
                // Resend an identical ID/payload; CDA must answer from the committed cache.
                // 响应丢失时使用相同 ID 重发，禁止产生第二次取货事务。
                silentRetransmits++;
                if(!sendPending()){
                    clearPending();
                    show("server_unavailable");
                }
            }
        }

        if(retryPlacementPending&&!shouldContinueSchematicSupply(retryPath)){
            clearPrefetchedItem();
            clearRetryPlacement();
        }

        if(retryPlacementPending&&clientTicks>=retryPlacementAtTick){
            // Another native Easy Place tick may have already consumed the newly
            // delivered item. A missing inventory item is not itself sync failure.
            if(hasCompletedTarget()){
                LOGGER.debug("[DT/SMS] placement_target_completed target={}",
                        BlockPos.of(retryPlacementTargetPos));
                clearRetryPlacement();
            }else if(retryPath==PlacementPath.PREFETCH){
                // A gaze refill never places a block. Once the inventory
                // actually receives B, ask Litematica's native picker to
                // select B (which can stow held A) before the user's click.
                if(hasSyncedMaterial()){
                    if(MinecraftCompat.screen(mc)==null && !otherAutoTakeActive())
                        MaterialSupplyGazePrefetch.pickIfAimed(
                                mc,retryPlacementStack,isNativeHoldActive(PlacementPath.LEGACY));
                    clearRetryPlacement();
                }else if(now>=retryInventoryDeadlineNanos){
                    clearRetryPlacement();
                    prefetchCooldownUntilNanos=now+PREFETCH_COOLDOWN_NANOS;
                }else retryPlacementAtTick=clientTicks+1L;
            }else if(isNativeHoldActive(retryPath)){
                // Litematica's own easyPlaceOnUseTick performs held-click placement.
                // A DT replay here duplicates the attempt, can hit its cooldown,
                // and produces easy_place_fail after a successful native placement.
                if(hasRequiredItemInHand()){
                    clearRetryPlacement();
                }else if(now>=retryInventoryDeadlineNanos){
                    boolean delivered=hasSyncedMaterial();
                    clearRetryPlacement();
                    show(delivered?"hand_swap_failed":"inventory_sync_failed");
                }else retryPlacementAtTick=clientTicks+1L;
            }else if(retryAwaitingHand){
                // One Litematica pick may send an asynchronous slot swap.
                // Do not call Easy Place again while that swap is unfinished.
                if(hasRequiredItemInHand()){
                    retryPlacement();
                }else if(now>=retryHandDeadlineNanos){
                    LOGGER.warn("[DT/SMS] hotbar_swap_timeout target={} item={}",
                            BlockPos.of(retryPlacementTargetPos),
                            MinecraftCompat.itemId(retryPlacementStack));
                    clearRetryPlacement();
                    show("hand_swap_failed");
                }else retryPlacementAtTick=clientTicks+1L;
            }else if(hasSyncedMaterial()){
                retryPlacement();
            }else if(now>=retryInventoryDeadlineNanos){
                LOGGER.warn("[DT/SMS] inventory_delivery_timeout item={} target={}",
                        MinecraftCompat.itemId(retryPlacementStack),
                        BlockPos.of(retryPlacementTargetPos));
                clearRetryPlacement();
                show("inventory_sync_failed");
            }else retryPlacementAtTick=clientTicks+1L;
        }
        // Strictly optional: a SINGLE-mode prefetch only when idle, in-world,
        // and no other stock or placement operation is in flight.
        if(!pending&&!retryPlacementPending&&!retryingPlacement&&!MaterialSupplyClientAreas.isSelecting())
            tickGazePrefetch(mc,now);
    }

    private static void tickGazePrefetch(Minecraft mc,long now){
        if(mc.player==null||mc.level==null
                ||MinecraftCompat.screen(mc)!=null
                ||!shouldContinueSchematicSupply(PlacementPath.PREFETCH)
                ||!MaterialSupplyProfileClient.isAcknowledged()
                ||now<prefetchCooldownUntilNanos
                ||(SchematicSupplyRefillMode)Configs.Tweaks.SCHEMATIC_SUPPLY_REFILL_MODE
                        .getOptionListValue()!=SchematicSupplyRefillMode.SINGLE
                ||(!DdsClientNetwork.canSend(REQUEST_C2S)
                        &&!DdsClientNetwork.canSend(BATCH_REQUEST_C2S))
                ||mc.player.getAbilities().instabuild||mc.player.isSpectator())return;

        // Avoid racing an active Printer or another mod's gaze-auto-take.
        if(now<printerActivityUntilNanos||otherAutoTakeActive())return;
        MaterialSupplyGazePrefetch.Target gaze=MaterialSupplyGazePrefetch.find(
                mc,isNativeHoldActive(PlacementPath.LEGACY));
        if(gaze==null||!(gaze.item.getItem() instanceof BlockItem)
                ||!isDefaultStack(gaze.item))return;
        // Only the *same* reserved material suppresses another prefetch.
        // Holding A must not block prefetching B when the crosshair changes.
        if(!prefetchedItem.isEmpty()){
            boolean sameSession=mc.player==prefetchedPlayer&&mc.level==prefetchedLevel;
            boolean sameItem=sameStackIgnoringCount(prefetchedItem,gaze.item);
            if(MaterialSupplyRetryPolicy.keepGazeReservation(sameSession,sameItem,
                    hasInventoryMaterial(mc,prefetchedItem)))return;
            clearPrefetchedItem(); // bookkeeping only: never drop inventory items
        }
        if(!MaterialSupplyRetryPolicy.shouldGazePrefetch(true,true,
                hasInventoryMaterial(mc,gaze.item),false,false))return;
        startRequest(gaze.pos,gaze.item,PlacementPath.PREFETCH);
    }

    private static boolean otherAutoTakeActive(){
        if(!takeItOutChecked){
            takeItOutChecked=true;
            try{
                Class<?> type=Class.forName("net.maxbel.takeitout.client.TakeitoutClient");
                takeItOutAutoTake=type.getField("AUTOTAKEOUT");
            }catch(ReflectiveOperationException|LinkageError ignored){
                // Take It Out is optional and may not be installed.
            }
        }
        if(takeItOutAutoTake==null)return false;
        try{
            return takeItOutAutoTake.getBoolean(null);
        }catch(IllegalAccessException error){
            return false;
        }
    }

    private static boolean hasInventoryMaterial(Minecraft mc,ItemStack stack){
        if(mc==null||mc.player==null)return false;
        Inventory inventory=mc.player.getInventory();
        for(int slot=0;slot<inventory.getContainerSize();slot++)
            if(isMaterialInventorySlot(slot)&&sameStackIgnoringCount(inventory.getItem(slot),stack))return true;
        return false;
    }

    private static boolean isMaterialInventorySlot(int slot){
        return slot>=0&&(slot<Inventory.INVENTORY_SIZE||slot==Inventory.SLOT_OFFHAND);
    }

    private static void clearPrefetchedItem(){
        prefetchedItem=ItemStack.EMPTY;
        prefetchedPlayer=null;
        prefetchedLevel=null;
    }

    private static boolean startRequest(BlockPos targetPos,ItemStack requiredStack,PlacementPath path){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null||mc.player.getAbilities().instabuild||mc.player.isSpectator()){
            tracePrinterBlocked(path,"game_mode",targetPos,requiredStack);
            LOGGER.debug("[DT/SMS] request_blocked reason=game_mode");
            return false;
        }

        // The former GROUP placement scope is retired from the visible UI. Every
        // request targets one block; refill quantity is configured independently.
        if(!(requiredStack.getItem() instanceof BlockItem)){
            tracePrinterBlocked(path,"not_block_item",targetPos,requiredStack);
            LOGGER.debug("[DT/SMS] request_blocked reason=not_block_item item={}",requiredStack.getItem());
            return false;
        }
        if(!isDefaultStack(requiredStack)){
            tracePrinterBlocked(path,"components",targetPos,requiredStack);
            LOGGER.debug("[DT/SMS] request_blocked reason=components item={}",requiredStack.getItem());
            if(path!=PlacementPath.PREFETCH)show("component_unsupported");
            return true;
        }
        if(!DdsClientNetwork.canSend(REQUEST_C2S)
                &&!DdsClientNetwork.canSend(BATCH_REQUEST_C2S)){
            tracePrinterBlocked(path,"network_unavailable",targetPos,requiredStack);
            LOGGER.debug("[DT/SMS] request_blocked reason=network_unavailable");
            if(path!=PlacementPath.PREFETCH)show("server_unavailable");
            return true;
        }
        if(!MaterialSupplyProfileClient.isAcknowledged()){
            tracePrinterBlocked(path,"profile_not_acknowledged",targetPos,requiredStack);
            LOGGER.debug("[DT/SMS] request_blocked reason=profile_not_acknowledged");
            if(path!=PlacementPath.PREFETCH)show("profile_pending");
            return true;
        }

        SchematicSupplyFilterMode filterMode=
                (SchematicSupplyFilterMode)Configs.Tweaks.SCHEMATIC_SUPPLY_FILTER.getOptionListValue();
        List<String> selected=filterMode==SchematicSupplyFilterMode.WHITELIST
                ?Configs.Tweaks.SCHEMATIC_SUPPLY_WHITELIST.getStrings()
                :filterMode==SchematicSupplyFilterMode.BLACKLIST
                ?Configs.Tweaks.SCHEMATIC_SUPPLY_BLACKLIST.getStrings()
                :Collections.<String>emptyList();
        List<String> ids=RestockPreferencePolicy.effectiveIds(filterMode.name(),selected);
        boolean allowTools=Configs.Tweaks.SCHEMATIC_SUPPLY_ALLOW_TOOLS.getBooleanValue();
        boolean allowNonStackable=Configs.Tweaks.SCHEMATIC_SUPPLY_ALLOW_NONSTACKABLE.getBooleanValue();
        String itemId=MinecraftCompat.itemId(requiredStack);
        if(!SchematicSupplyFilter.allows(itemId,requiredStack.getMaxDamage()>0,
                requiredStack.getMaxStackSize(),allowTools,allowNonStackable,filterMode,ids)){
            tracePrinterBlocked(path,"filtered filter="+filterMode,targetPos,requiredStack);
            LOGGER.debug("[DT/SMS] request_blocked reason=filtered item={} filter={}",itemId,filterMode);
            if(path==PlacementPath.PREFETCH)
                prefetchCooldownUntilNanos=System.nanoTime()+PREFETCH_COOLDOWN_NANOS;
            else show("filtered");
            return true;
        }

        // Refill quantity is distinct from SINGLE/GROUP schematic placement scope.
        // 单次材料补充数量独立于投影放置范围，旧端仍只请求一个物品。
        SchematicSupplyRefillMode refillMode=(SchematicSupplyRefillMode)
                Configs.Tweaks.SCHEMATIC_SUPPLY_REFILL_MODE.getOptionListValue();
        // V2 count=1 short-circuits when the server sees any matching inventory
        // stack. Printer may still be blocked by its reserve policy, so use V1
        // for its SINGLE refill; V1 adds exactly one item to a compatible stack.
        boolean legacySinglePrinter=MaterialSupplyRetryPolicy.preferLegacySinglePrinterRequest(
                path==PlacementPath.PRINTER,refillMode==SchematicSupplyRefillMode.SINGLE,
                DdsClientNetwork.canSend(REQUEST_C2S));
        boolean batch=DdsClientNetwork.canSend(BATCH_REQUEST_C2S)&&!legacySinglePrinter;
        pendingRequestChannel=batch?BATCH_REQUEST_C2S:REQUEST_C2S;
        pendingRefillMode=refillMode;
        pendingRequested=batch?MaterialSupplyRetryPolicy.requestCount(
                refillMode==SchematicSupplyRefillMode.SINGLE,
                refillCount(refillMode,itemId,requiredStack.getMaxStackSize())):1;
        pendingTargetPos=targetPos.asLong();
        pendingPlacementTargetPos=pendingTargetPos;
        pendingPath=path;
        pendingStack=requiredStack.copy();
        pendingStack.setCount(1);
        pendingPrinterInventoryCountBefore=path==PlacementPath.PRINTER
                ?countInventoryMaterial(mc.player,pendingStack):0;
        pendingPlacementBefore=mc.level.getBlockState(targetPos);
        pendingItemId=itemId;
        pendingFilterMode=filterMode.name().toLowerCase(Locale.ROOT);
        pendingFilterIds=String.join(",",ids);
        pendingAllowTools=allowTools;
        pendingAllowNonStackable=allowNonStackable;
        pendingPlayer=mc.player;
        pendingLevel=mc.level;
        pendingStartedNanos=System.nanoTime();
        pendingDeadlineNanos=pendingStartedNanos+REQUEST_TIMEOUT_NANOS;
        pendingBusyReplies=0;
        pendingContinueReplies=0;
        pendingSerial=nextRequestId();
        pending=true;

        if(path==PlacementPath.PREFETCH){
            prefetchedItem=pendingStack.copy();
            prefetchedPlayer=pendingPlayer;
            prefetchedLevel=pendingLevel;
        }
        if(!sendPending()){
            tracePrinterBlocked(path,"send_failed",targetPos,requiredStack);
            LOGGER.debug("[DT/SMS] request_blocked reason=send_failed item={} target={}",itemId,targetPos);
            clearPending();
            if(path==PlacementPath.PREFETCH){
                clearPrefetchedItem();
                prefetchCooldownUntilNanos=System.nanoTime()+PREFETCH_COOLDOWN_NANOS;
            }else show("server_unavailable");
            return true;
        }
        if(path==PlacementPath.PRINTER)
            tracePrinter("request_sent",targetPos,itemId,
                    "id="+pendingSerial+" channel="+pendingRequestChannel+" requested="+pendingRequested);
        LOGGER.debug("[DT/SMS] request_sent id={} item={} target={} requested={}",pendingSerial,itemId,targetPos,pendingRequested);
        return true;
    }

    /** V1 remains eight fields; V2 adds a bounded requested item count. */
    private static boolean sendPending(){
        CompoundTag packet=new CompoundTag();
        packet.putInt("request_id",pendingSerial);
        packet.putLong("target_pos",pendingTargetPos);
        packet.putString("item_id",pendingItemId);
        if(BATCH_REQUEST_C2S.equals(pendingRequestChannel))
            packet.putInt("count",pendingRequested);
        packet.putString("mode","single");
        packet.putString("filter_mode",pendingFilterMode);
        packet.putInt("allow_tools",pendingAllowTools?1:0);
        packet.putInt("allow_nonstackable",pendingAllowNonStackable?1:0);
        packet.putString("filter_ids",pendingFilterIds);
        if(!DdsClientNetwork.send(pendingRequestChannel,packet))return false;
        pendingLastSendNanos=System.nanoTime();
        return true;
    }

    private static void onResult(CompoundTag data,boolean batch){
        if(!pending||MinecraftCompat.intOr(data,"request_id",0)!=pendingSerial
                ||batch!=BATCH_REQUEST_C2S.equals(pendingRequestChannel))return;
        Minecraft mc=Minecraft.getInstance();
        if(!Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue()){
            cancelSupply();
            return;
        }
        if(mc.player!=pendingPlayer||mc.level!=pendingLevel
                ||!MaterialSupplyProfileClient.isAcknowledged()){
            clearPending();
            return;
        }

        String status=MinecraftCompat.stringOr(data,"status","");
        int resultMoved=MinecraftCompat.intOr(data,"moved",0);
        if(resultMoved<0||resultMoved>pendingRequested
                ||(batch&&MinecraftCompat.intOr(data,"requested",-1)!=pendingRequested)){
            boolean gaze=pendingPath==PlacementPath.PREFETCH;
            boolean disabled=pendingSupplyDisabled||!shouldContinueSchematicSupply(pendingPath);
            clearPending();
            if(gaze||disabled)clearPrefetchedItem();
            if(gaze)prefetchCooldownUntilNanos=System.nanoTime()+PREFETCH_COOLDOWN_NANOS;
            else if(!disabled)show("failed");
            return;
        }
        if(pendingPath==PlacementPath.PRINTER)
            tracePrinter("request_result",BlockPos.of(pendingTargetPos),pendingItemId,
                    "id="+pendingSerial+" status="+status+" moved="+resultMoved);
        LOGGER.debug("[DT/SMS] request_result id={} status={} moved={}",pendingSerial,status,resultMoved);
        if(MaterialSupplyRetryPolicy.noWithdrawalNeeded(status)){
            // CDA has confirmed either a matching item still exists in the
            // player's server inventory, or the final target is already placed.
            // No withdrawal occurred; never invent a client item or replay a
            // previously completed placement.
            if(pendingPath==PlacementPath.PRINTER&&"already_available".equals(status)){
                clearPrinterNoMaterialState(pendingItemId);
                rememberPrinterMaterial();
            }
            if(pendingPath!=PlacementPath.PRINTER
                    &&"already_available".equals(status)
                    &&!pendingSupplyDisabled
                    &&shouldContinueSchematicSupply(pendingPath)
                    &&hasInventoryMaterial(mc,pendingStack)
                    &&MinecraftCompat.screen(mc)==null
                    &&!otherAutoTakeActive())
                MaterialSupplyGazePrefetch.pickIfAimed(
                        mc,pendingStack,isNativeHoldActive(PlacementPath.LEGACY));
            clearPending();
            clearPrefetchedItem();
            prefetchCooldownUntilNanos=System.nanoTime()+PREFETCH_COOLDOWN_NANOS;
            return;
        }
        boolean continueWithNewId=MaterialSupplyRetryPolicy.retryWithNewRequestId(status);
        if("busy".equals(status)||continueWithNewId){
            // Do not advance a projection scan after Easy Place is disabled.
            // 关闭轻松放置后，不再继续投影取材扫描。
            if(pendingSupplyDisabled||!shouldContinueSchematicSupply(pendingPath)){
                clearPending();
                clearPrefetchedItem();
                return;
            }
            if("busy".equals(status))pendingBusyReplies++;
            else pendingContinueReplies++;
            retryWithNewId=continueWithNewId;
            // A continuation uses CDA's 100ms normal-scan interval.
            // Count the already elapsed network RTT from the original send,
            // instead of adding another full 100ms after receiving the reply.
            long now=System.nanoTime();
            retryRequestAtNanos=retryWithNewId
                    ?MaterialSupplyRetryPolicy.continuationRetryAt(
                            now,pendingLastSendNanos,CONTINUE_RETRY_NANOS)
                    :now+REQUEST_RETRY_NANOS;
            return;
        }

        if(LOGGER.isDebugEnabled()){
            long elapsedMs=(System.nanoTime()-pendingStartedNanos)/1_000_000L;
            LOGGER.debug("[DT/SMS] request_timing id={} item={} status={} elapsed_ms={} busy={} continue={} sent_count={}",
                    pendingSerial,pendingItemId,status,elapsedMs,
                    pendingBusyReplies,pendingContinueReplies,1+silentRetransmits+pendingBusyReplies+pendingContinueReplies);
        }

        int moved=resultMoved;
        if("moved".equals(status)&&moved>0){
            if(pendingRefillMode==SchematicSupplyRefillMode.SMART)
                recordSmartRefill(pendingItemId);
            if(pendingPath==PlacementPath.PRINTER){
                // Inventory sync and retries remain native Printer responsibilities.
                // 物品同步后由打印机原生迭代继续，禁止DT重放旧打印目标。
                clearPrinterNoMaterialState(pendingItemId);
                rememberPrinterMaterial();
                clearPending();
                return;
            }
            // A committed transfer stays in inventory; never auto-pick or replay
            // after the user has turned Easy Place off.
            // 已提交的材料保留在背包中；关闭轻松放置后不自动选物或重放。
            if(pendingSupplyDisabled||!shouldContinueSchematicSupply(pendingPath)){
                clearPending();
                clearPrefetchedItem();
                return;
            }
            retryPlacementTargetPos=pendingPlacementTargetPos;
            retryPath=pendingPath;
            retryPlacementStack=pendingStack.copy();
            retryTargetBefore=pendingPlacementBefore;
            retryPlacementPlayer=pendingPlayer;
            retryPlacementLevel=pendingLevel;
            retryPlacementAtTick=clientTicks+1L;
            retryInventoryDeadlineNanos=System.nanoTime()+PLACEMENT_HAND_SYNC_TIMEOUT_NANOS;
            retryPlacementPending=true;
            clearPending();
            return;
        }

        if(pendingSupplyDisabled||!shouldContinueSchematicSupply(pendingPath)){
            clearPending();
            clearPrefetchedItem();
            return;
        }
        boolean gaze=pendingPath==PlacementPath.PREFETCH;
        boolean printer=pendingPath==PlacementPath.PRINTER;
        String failedItem=pendingItemId;
        clearPending();
        if(gaze){
            clearPrefetchedItem();
            prefetchCooldownUntilNanos=System.nanoTime()+PREFETCH_COOLDOWN_NANOS;
        }else if(printer&&"no_material".equals(status)){
            long now=System.nanoTime();
            PRINTER_NO_MATERIAL_RETRY_AFTER.put(
                    failedItem,now+PRINTER_NO_MATERIAL_RETRY_NANOS);
            Long lastNotice=LAST_PRINTER_NO_MATERIAL_NOTICE.get(failedItem);
            if(lastNotice==null||now-lastNotice>=PRINTER_NO_MATERIAL_NOTICE_NANOS){
                LAST_PRINTER_NO_MATERIAL_NOTICE.put(failedItem,now);
                show("no_material");
            }
        }else show(resultKey(status));
    }

    private static void retryPlacement(){
        retryPlacementPending=false;
        Minecraft mc=Minecraft.getInstance();
        if(!Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue()
                ||mc.player!=retryPlacementPlayer||mc.level!=retryPlacementLevel
                ||!MaterialSupplyProfileClient.isAcknowledged()
                ||!isEasyPlaceModeEnabled(retryPath)){
            show("received_not_placed");
            clearRetryPlacement();
            return;
        }

        LOGGER.debug("[DT/SMS] retry_placement target={} item={}",
                BlockPos.of(retryPlacementTargetPos),MinecraftCompat.itemId(retryPlacementStack));
        boolean previouslyWaiting=retryAwaitingHand;
        retryingPlacement=true;
        retryHookReached=false;
        retryWaitingForHand=false;
        try{
            boolean invoked=invokeEasyPlace(retryPath);
            if(MaterialSupplyRetryPolicy.waitForHand(invoked,retryHookReached,
                    retryWaitingForHand,previouslyWaiting,
                    System.nanoTime(),retryInventoryDeadlineNanos)){
                if(!previouslyWaiting)retryHandDeadlineNanos=System.nanoTime()+HAND_SWAP_TIMEOUT_NANOS;
                retryAwaitingHand=true;
                // Litematica already attempted the native inventory swap.
                // Wait for the required stack in hand instead of repeating swaps.
                retryPlacementPending=true;
                retryPlacementAtTick=clientTicks+1L;
                return;
            }
            if(hasCompletedTarget()){
                LOGGER.debug("[DT/SMS] placement_completed_during_retry target={}",
                        BlockPos.of(retryPlacementTargetPos));
            }else if(retryWaitingForHand)show("hand_swap_failed");
            else if(MaterialSupplyRetryPolicy.retryWithoutHook(invoked,retryHookReached,
                    ++unhookedRetries,MAX_UNHOOKED_RETRIES,
                    System.nanoTime(),retryInventoryDeadlineNanos)){
                // Litematica's own cooldown/position cache can reject an early
                // retry before our item-pick hook. Retry the same funded intent
                // briefly, never requesting another item.
                retryPlacementPending=true;
                retryPlacementAtTick=clientTicks+2L;
            }else if(!invoked||!retryHookReached){
                LOGGER.debug("[DT/SMS] retry_could_not_reach_pick_hook target={}",
                        BlockPos.of(retryPlacementTargetPos));
                show("received_not_placed");
            }
        }finally{
            retryingPlacement=false;
            if(!retryPlacementPending)clearRetryPlacement();
        }
    }

    private static boolean invokeEasyPlace(PlacementPath path){
        try{
            if(path==PlacementPath.POST_REWRITE){
                Class<?> type=Class.forName("fi.dy.masa.litematica.util.EasyPlaceUtils");
                type.getMethod("handleEasyPlaceWithMessage").invoke(null);
            }else if(path==PlacementPath.LEGACY){
                // 26.3: the public handleEasyPlace wrapper turns cooldown /
                // already-placed FAIL into a user warning. Resume the native
                // action directly (not a second right click or custom packet).
                if(legacyEasyPlaceAction==null){
                    Class<?> type=Class.forName("fi.dy.masa.litematica.util.WorldUtils");
                    Method method=type.getDeclaredMethod("doEasyPlaceAction",Minecraft.class);
                    method.setAccessible(true);
                    legacyEasyPlaceAction=method;
                }
                legacyEasyPlaceAction.invoke(null,Minecraft.getInstance());
            }else{
                // Keep the EasyPlaceFix integration on its existing path.
                Class<?> type=Class.forName("fi.dy.masa.litematica.util.WorldUtils");
                type.getMethod("handleEasyPlace",Minecraft.class)
                        .invoke(null,Minecraft.getInstance());
            }
            return true;
        }catch(ReflectiveOperationException|SecurityException error){
            LOGGER.warn("Unable to resume schematic placement after material retrieval",error);
            return false;
        }
    }

    private static boolean isNativeHoldActive(PlacementPath path){
        if(path!=PlacementPath.LEGACY)return false;
        try{
            Class<?> generic=Class.forName("fi.dy.masa.litematica.config.Configs$Generic");
            Object holdOption=generic.getField("EASY_PLACE_HOLD_ENABLED").get(null);
            if(!Boolean.TRUE.equals(holdOption.getClass()
                    .getMethod("getBooleanValue").invoke(holdOption)))return false;
            Class<?> hotkeys=Class.forName("fi.dy.masa.litematica.config.Hotkeys");
            Object activation=hotkeys.getField("EASY_PLACE_ACTIVATION").get(null);
            Object keybind=activation.getClass().getMethod("getKeybind").invoke(activation);
            return Boolean.TRUE.equals(keybind.getClass()
                    .getMethod("isKeybindHeld").invoke(keybind));
        }catch(ReflectiveOperationException error){
            return false; // Fall back to a single guarded replay when unavailable.
        }
    }

    private static int refillCount(SchematicSupplyRefillMode mode,String itemId,int maxStackSize){
        int limit=Math.min(64,Math.max(1,maxStackSize));
        if(mode==SchematicSupplyRefillMode.STACK)return limit;
        if(mode==SchematicSupplyRefillMode.SINGLE)return 1;

        long now=System.nanoTime();
        // Smart mode starts small and scales only when real same-item shortages recur.
        // 智能模式首次少取，只有同材料持续消耗才逐步加大补货量。
        return SMART_REFILL_TRACKER.nextCount(itemId,now,limit);
    }

    private static void recordSmartRefill(String itemId){
        long now=System.nanoTime();
        // Advance the adaptive ramp only after the server confirms item movement.
        // 仅在服务端确认材料到账后递增智能补货档位，拒绝或超时不计次。
        SMART_REFILL_TRACKER.recordSuccess(itemId,now);
    }

    private static boolean hasCompletedTarget(){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=retryPlacementPlayer||mc.level!=retryPlacementLevel
                ||mc.level==null||retryTargetBefore==null
                ||!(retryPlacementStack.getItem() instanceof BlockItem))return false;
        BlockState current=mc.level.getBlockState(BlockPos.of(retryPlacementTargetPos));
        BlockItem item=(BlockItem)retryPlacementStack.getItem();
        // Compare to the exact state captured *before* requesting stock.
        // The block must change, and its new block type must be the one ordered.
        // This also accepts transitions such as a half slab becoming a double slab.
        return MaterialSupplyRetryPolicy.targetCompleted(current!=retryTargetBefore,
                current.is(item.getBlock()));
    }

    private static boolean hasRequiredItemInHand(){
        Minecraft mc=Minecraft.getInstance();
        return mc.player!=null&&mc.player==retryPlacementPlayer
                &&mc.level==retryPlacementLevel
                &&(sameStackIgnoringCount(mc.player.getMainHandItem(),retryPlacementStack)
                    ||sameStackIgnoringCount(mc.player.getOffhandItem(),retryPlacementStack));
    }

    private static boolean hasSyncedMaterial(){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||mc.level!=retryPlacementLevel||mc.player!=retryPlacementPlayer)return false;
        // Server inventory sync is authoritative; response alone does not imply local delivery.
        return hasInventoryMaterial(mc,retryPlacementStack);
    }

    /**
     * Keeps Printer stock independent while requiring an active Litematica Easy Place path.
     * 保持打印机补货独立，同时要求 Litematica 轻松放置路径处于启用状态。
     */
    private static boolean shouldContinueSchematicSupply(PlacementPath path){
        boolean enabled=Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED.getBooleanValue();
        boolean printerPath=path==PlacementPath.PRINTER;
        return MaterialSupplyRetryPolicy.shouldContinueSchematicSupply(
                enabled,printerPath,enabled&&!printerPath&&isEasyPlaceModeEnabled(path));
    }

    /**
     * Reads the global Easy Place toggle once and reuses its option getter.
     * 只解析一次轻松放置总开关，并复用其配置读取方法。
     */
    private static boolean isEasyPlaceModeEnabled(){
        if(!easyPlaceModeLookupAttempted){
            easyPlaceModeLookupAttempted=true;
            try{
                Class<?> generic=Class.forName("fi.dy.masa.litematica.config.Configs$Generic");
                easyPlaceModeOption=generic.getField("EASY_PLACE_MODE").get(null);
                easyPlaceModeGetter=easyPlaceModeOption.getClass().getMethod("getBooleanValue");
            }catch(ReflectiveOperationException|SecurityException|LinkageError error){
                easyPlaceModeUnavailable=true;
                LOGGER.warn("Unable to read Litematica Easy Place mode; schematic supply is disabled",error);
            }
        }
        if(easyPlaceModeUnavailable)return false;
        try{
            return Boolean.TRUE.equals(easyPlaceModeGetter.invoke(easyPlaceModeOption));
        }catch(ReflectiveOperationException|SecurityException|LinkageError error){
            easyPlaceModeUnavailable=true;
            LOGGER.warn("Unable to read Litematica Easy Place mode; schematic supply is disabled",error);
            return false;
        }
    }

    private static boolean isEasyPlaceModeEnabled(PlacementPath path){
        if(path==PlacementPath.PRINTER)return true;
        if(!isEasyPlaceModeEnabled())return false;
        // Gaze prefetch is not tied to either of Litematica's placement implementations.
        // 准星预取不依赖 Litematica 的具体放置实现。
        if(path==PlacementPath.PREFETCH)return true;
        try{
            Class<?> generic=Class.forName("fi.dy.masa.litematica.config.Configs$Generic");
            Object postRewrite=generic.getField("EASY_PLACE_POST_REWRITE").get(null);
            boolean rewritten=Boolean.TRUE.equals(easyPlaceModeGetter.invoke(postRewrite));
            if(rewritten!=(path==PlacementPath.POST_REWRITE))return false;
            if(path!=PlacementPath.EASY_PLACE_FIX)return true;

            Class<?> fix=Class.forName("org.uiop.easyplacefix.config.easyPlacefixConfig");
            Object fixOption=fix.getField("ENABLE_FIX").get(null);
            boolean fixEnabled=Boolean.TRUE.equals(
                    fixOption.getClass().getMethod("getBooleanValue").invoke(fixOption));
            Class<?> placement=Class.forName("fi.dy.masa.litematica.util.PlacementHandler");
            Object protocol=placement.getMethod("getEffectiveProtocolVersion").invoke(null);
            return fixEnabled&&"SLAB_ONLY".equals(String.valueOf(protocol));
        }catch(ReflectiveOperationException|SecurityException|LinkageError error){
            LOGGER.warn("Unable to verify schematic placement state",error);
            return false;
        }
    }

    private static boolean isDefaultStack(ItemStack stack){
        ItemStack normalized=stack.copy();
        normalized.setCount(1);
        return sameStackIgnoringCount(normalized,new ItemStack(stack.getItem(),1));
    }

    private static boolean sameStackIgnoringCount(ItemStack first,ItemStack second){
        if(first==null||second==null||first.isEmpty()||second.isEmpty())return false;
        ItemStack a=first.copy(),b=second.copy();
        a.setCount(1);
        b.setCount(1);
        return ItemStack.matches(a,b);
    }

    private static String resultKey(String status){
        if("no_material".equals(status))return "no_material";
        if("filtered".equals(status))return "filtered";
        if("inventory_full".equals(status))return "inventory_full";
        if("denied".equals(status))return "denied";
        if("qca_busy".equals(status))return "source_busy";
        if("invalid_target".equals(status))return "invalid_target";
        if("inventory_changed".equals(status))return "target_changed";
        if("unsupported_dimension".equals(status)||"unsupported".equals(status)
                ||"unavailable".equals(status))return "server_unavailable";
        return "failed";
    }

    private static int nextRequestId(){
        if(++requestSerial<=0)requestSerial=1;
        return requestSerial;
    }

    private static boolean equals(String first,String second){
        return first==null?second==null:first.equals(second);
    }

    private static void show(String key){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||mc.player==null)return;
        long now=System.nanoTime();
        Long previous=LAST_FAILURE_NOTICE.get(key);
        if(previous!=null&&now-previous<FAILURE_NOTICE_INTERVAL_NANOS)return;
        LAST_FAILURE_NOTICE.put(key,now);
        MinecraftCompat.overlayMessage(mc,MinecraftCompat.translatable("dds-tweak.material_supply.sms."+key));
    }

    private static void clearPrinterNoMaterialState(String itemId){
        if(itemId==null)return;
        PRINTER_NO_MATERIAL_RETRY_AFTER.remove(itemId);
        LAST_PRINTER_NO_MATERIAL_NOTICE.remove(itemId);
    }

    private static void clearPending(){
        pending=false;
        retryWithNewId=false;
        pendingSupplyDisabled=false;
        pendingSerial=0;
        pendingTargetPos=0L;
        pendingPlacementTargetPos=0L;
        pendingPath=PlacementPath.POST_REWRITE;
        pendingDeadlineNanos=0L;
        retryRequestAtNanos=0L;
        pendingLastSendNanos=0L;
        pendingStartedNanos=0L;
        pendingBusyReplies=0;
        pendingContinueReplies=0;
        silentRetransmits=0;
        pendingItemId=null;
        pendingFilterMode=null;
        pendingFilterIds=null;
        pendingRequestChannel=null;
        pendingRequested=0;
        pendingStack=ItemStack.EMPTY;
        pendingPrinterInventoryCountBefore=0;
        pendingPlacementBefore=null;
        pendingPlayer=null;
        pendingLevel=null;
    }

    private static void clearRetryPlacement(){
        retryPlacementPending=false;
        retryPlacementTargetPos=0L;
        retryPath=PlacementPath.POST_REWRITE;
        retryPlacementAtTick=0L;
        retryInventoryDeadlineNanos=0L;
        retryPlacementStack=ItemStack.EMPTY;
        retryTargetBefore=null;
        retryPlacementPlayer=null;
        retryPlacementLevel=null;
        retryHookReached=false;
        retryWaitingForHand=false;
        retryAwaitingHand=false;
        retryHandDeadlineNanos=0L;
        unhookedRetries=0;
    }

    private static void reset(){
        cancelSupply();
        requestSerial=0;
        clientTicks=0L;
    }

    // Preserve request IDs across toggles so a late reply cannot fund a new placement.
    // 同一连接内开关取材时保留请求序号，避免迟到的回执触发新放置。
    private static void cancelSupply(){
        clearPending();
        clearRetryPlacement();
        clearPrefetchedItem();
        MaterialSupplyGazePrefetch.reset();
        prefetchCooldownUntilNanos=0L;
        LAST_FAILURE_NOTICE.clear();
        PRINTER_NO_MATERIAL_RETRY_AFTER.clear();
        LAST_PRINTER_NO_MATERIAL_NOTICE.clear();
        SMART_REFILL_TRACKER.clear();
        clearPrinterDelivery();
        printerActivityUntilNanos=0L;
        retryingPlacement=false;
    }
}
//#else
//$$ public final class MaterialSupplySmsClient {
//$$     private MaterialSupplySmsClient(){}
//$$     public static void initialize(){}
//$$     public static void onClientTick(){}
//$$ }
//#endif
