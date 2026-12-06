package ddstweak.feature.cameraplayerselector;

import ddstweak.config.Configs;
import ddstweak.config.Hotkeys;
import ddstweak.platform.minecraft.MinecraftCompat;
import net.minecraft.client.Minecraft;

/**
 * Press-to-open Camera navigation screen. The server command tree remains authoritative.
 * 负责打开相机导航界面，服务端仍决定指令权限。
 */
public final class CameraPlayerSelectorFeature {
    private static boolean initialized;
    private CameraPlayerSelectorFeature(){}

    public static synchronized void initialize(){
        if(initialized)return;
        Hotkeys.CAMERA_PLAYER_SELECTOR.getKeybind().setCallback((action,key)->open());
        //#if MC >= 11800 && MC < 12106
        //$$ CameraTooltipRuleComponent.register();
        //#endif
        initialized=true;
    }

    static void finishAction(CameraPlayerSelectorScreen screen){
        Minecraft minecraft=Minecraft.getInstance();
        if(MinecraftCompat.screen(minecraft)==screen)MinecraftCompat.setScreen(minecraft,null);
    }

    private static boolean open(){
        Minecraft minecraft=Minecraft.getInstance();
        if(minecraft==null
                ||!Configs.Tweaks.CAMERA_PLAYER_SELECTOR.getBooleanValue()
                ||minecraft.player==null
                ||minecraft.getConnection()==null
                ||MinecraftCompat.screen(minecraft)!=null)return false;

        try{
            CameraPlayerSelectorScreen screen=new CameraPlayerSelectorScreen(
                    CameraSelectorCompat.snapshotPlayers(minecraft),
                    CameraCommandProfileStore.load(minecraft)
            );
            MinecraftCompat.setScreen(minecraft,screen);
            return true;
        }catch(IllegalStateException failure){
            System.err.println("[DDS Tweak] Cannot open Camera config: "+failure.getMessage());
            return false;
        }
    }
}
