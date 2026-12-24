package ddstweak.feature.startupsound;

import ddstweak.config.Configs;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Plays the configured startup cue once after client initialization.
 * 客户端初始化完成后按配置播放一次启动音效。
 */
public final class ClientStartupSound {
    private static boolean pending=true;

    private ClientStartupSound(){}

    public static void initialize(){
        ClientTickEvents.END_CLIENT_TICK.register(ClientStartupSound::onClientTick);
    }

    private static void onClientTick(Minecraft minecraft){
        if(!pending)return;
        if(!Configs.Tweaks.CLIENT_STARTUP_SOUND.getBooleanValue()){
            pending=false;
            return;
        }
        if(minecraft.getSoundManager().getAvailableSounds().isEmpty())return;

        pending=false;
        //#if MC >= 260400
        //$$ minecraft.getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP)));
        //#else
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP,1.0F));
        //#endif
    }
}
