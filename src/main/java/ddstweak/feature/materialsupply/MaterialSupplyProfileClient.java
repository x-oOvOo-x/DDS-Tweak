package ddstweak.feature.materialsupply;

import ddstweak.config.Configs;
import ddstweak.network.DdsClientNetwork;
import ddstweak.network.DdsClientSessionHooks;
import ddstweak.platform.minecraft.MinecraftCompat;
import net.minecraft.nbt.CompoundTag;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Synchronizes validated local geometry with the current DDS server.
 * An acknowledgement confirms geometry storage only, never permission to withdraw items.
 * 同步当前玩家活跃区域；服务端确认接收不等于开启取材。
 */
public final class MaterialSupplyProfileClient {
    private static final Logger LOGGER=LogManager.getLogger("DDS Tweak");
    public static final String PROFILE_C2S="material_supply_profile_c2s";
    public static final String STATUS_S2C="material_supply_profile_status_s2c";
    private static final long SEND_COOLDOWN_NANOS=500_000_000L;
    private static final long ACK_TIMEOUT_NANOS=3_000_000_000L;
    private static boolean initialized,accepted,pending;
    private static String lastSent="",lastStatus="unavailable",localFailure;
    private static int nextSerial,pendingSerial,serverConsent=-1;
    private static long lastSentAt,lastCheckedAt;

    private MaterialSupplyProfileClient(){}

    public static synchronized void initialize(){
        if(initialized)return;
        DdsClientNetwork.registerC2S(PROFILE_C2S);
        DdsClientNetwork.registerS2CHandler(STATUS_S2C,MaterialSupplyProfileClient::onStatus);
        DdsClientSessionHooks.registerResetHook(MaterialSupplyProfileClient::reset);
        initialized=true;
    }
    private static void reset(){
        lastSent="";lastSentAt=0;lastCheckedAt=0;pendingSerial=0;
        pending=false;accepted=false;lastStatus="unavailable";localFailure=null;serverConsent=-1;
    }

    /** An edit invalidates the previous ACK before the next 350ms polling interval. */
    public static void onProfileEdited(){
        lastSent="";lastCheckedAt=0;pendingSerial=0;
        pending=false;accepted=false;lastStatus="pending";localFailure=null;serverConsent=-1;
    }

    public static void onClientTick(){
        if(!DdsClientNetwork.canSend(PROFILE_C2S)){
            reset();
            return;
        }
        // Profile JSON cloning is needed only periodically, not on every client tick.
        // 减少每 tick 的序列化开销，区域编辑仍会在下一轮同步。
        long now=System.nanoTime();
        if(lastCheckedAt!=0&&now-lastCheckedAt<350_000_000L)return;
        lastCheckedAt=now;
        // If the local profile becomes unavailable/corrupt, explicitly clear the
        // server's previously accepted regions instead of silently resetting UI state.
        // 配置失效必须主动撤销服务端旧区域，不可只在客户端清空回执。
        MaterialSupplyProfileWire.Snapshot snapshot;
        try{
            MaterialSourceCatalog catalog=MaterialSupplyClientAreas.snapshot();
            localFailure=catalog==null?"unavailable":null;
            snapshot=catalog==null?MaterialSupplyProfileWire.empty():MaterialSupplyProfileWire.encode(catalog);
        }catch(IllegalArgumentException error){
            localFailure="invalid";
            snapshot=MaterialSupplyProfileWire.empty();
        }
        // Geometry synchronization alone never opts the user into consuming
        // shared warehouse stock. Default OFF; SMS and personal restock are separate.
        // 仅在用户明确启用远程补货且有有效活跃区域时授权共享仓库取材。
        boolean consent=localFailure==null&&snapshot.regionCount>0
                &&Configs.Tweaks.MATERIAL_REMOTE_RESTOCK_ENABLED.getBooleanValue();
        String fingerprint=snapshot.fingerprint()+"|remote="+consent;
        if(!fingerprint.equals(lastSent)){
            // Invalidate any ACK for a superseded profile before send cooldown expires.
            // 编辑组后即刻撤销旧回执，避免旧服务端确认覆盖当前界面状态。
            pending=false;pendingSerial=0;accepted=false;lastStatus="pending";serverConsent=-1;
        }
        if(pending&&now-lastSentAt>=ACK_TIMEOUT_NANOS){
            pending=false;pendingSerial=0;accepted=false;lastSent="";
        }
        if(fingerprint.equals(lastSent))return;
        if(lastSentAt!=0&&now-lastSentAt<SEND_COOLDOWN_NANOS)return;
        CompoundTag packet=new CompoundTag();
        packet.putInt("request_id",++nextSerial);
        packet.putInt("format",MaterialSupplyProfileWire.FORMAT);
        packet.putInt("remote_restock",consent?1:0);
        packet.putString("active_group",snapshot.activeGroupId);
        packet.putString("regions",snapshot.regions);
        if(!DdsClientNetwork.send(PROFILE_C2S,packet))return;
        lastSent=fingerprint;pendingSerial=nextSerial;lastSentAt=now;
        LOGGER.debug("[DT/MaterialSupply] profile_sent request={} regions={} configEnabled={} consent={}",
                nextSerial,snapshot.regionCount,Configs.Tweaks.MATERIAL_REMOTE_RESTOCK_ENABLED.getBooleanValue(),consent);
        pending=true;accepted=false;lastStatus="pending";
    }

    private static void onStatus(CompoundTag data){
        if(!pending||MinecraftCompat.intOr(data,"request_id",0)!=pendingSerial)return;
        String status=MinecraftCompat.stringOr(data,"status","");
        if(!"stored".equals(status)&&!"invalid".equals(status)
                &&!"stale_or_busy".equals(status))return;
        pending=false;
        accepted="stored".equals(status)&&MinecraftCompat.intOr(data,"accepted",0)==1;
        serverConsent=accepted?MinecraftCompat.intOr(data,"remote_restock",-1):-1;
        LOGGER.debug("[DT/MaterialSupply] profile_ack request={} status={} remoteConsent={}",
                pendingSerial,status,serverConsent);
        lastStatus=accepted?"stored":status;
        if(!accepted)lastSent="";
    }

    /**
     * This status is solely about profile sync; inventory availability remains unknown.
     * 该状态仅表示来源组同步，不能用来推断仓库库存或权限。
     */
    public static String statusKey(){
        if(!DdsClientNetwork.canSend(PROFILE_C2S))return "unavailable";
        return localFailure==null?lastStatus:localFailure;
    }
    /** A geometry ACK alone is not a grant to withdraw remotely. */
    public static String remoteStatusKey(){
        if(!Configs.Tweaks.MATERIAL_REMOTE_RESTOCK_ENABLED.getBooleanValue())return "off";
        if(!DdsClientNetwork.canSend(PROFILE_C2S))return "unavailable";
        if(pending)return "pending";
        if(!accepted)return "unavailable";
        if(serverConsent==1)return "enabled";
        if(serverConsent==0)return "denied";
        return "unconfirmed"; // Older CDA builds do not echo this field.
    }

    public static boolean isAcknowledged(){
        return localFailure==null&&accepted&&!pending&&DdsClientNetwork.canSend(PROFILE_C2S);
    }

    /** True only when the currently acknowledged active source group contains regions. */
    public static boolean hasActiveRegions(){
        try{
            MaterialSourceCatalog current=MaterialSupplyClientAreas.snapshot();
            return current!=null&&MaterialSupplyProfileWire.encode(current).regionCount>0;
        }catch(RuntimeException error){
            return false;
        }
    }
}
