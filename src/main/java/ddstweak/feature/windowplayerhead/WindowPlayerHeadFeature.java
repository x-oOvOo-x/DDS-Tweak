package ddstweak.feature.windowplayerhead;

import ddstweak.config.Configs;
import ddstweak.platform.minecraft.MinecraftCompat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
//#if MC >= 260300
//$$ import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//$$ import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
//#endif
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.nio.file.Path;
import java.util.UUID;

/**
 * Coordinates player-head window icon setup and lifecycle.
 * 管理玩家头像窗口图标的初始化与生命周期。
 */
public final class WindowPlayerHeadFeature {
    private static boolean initialized;
//#if MC >= 260300
//$$ private static boolean startupRefreshPending;
//#endif
    private static volatile PlayerHeadRenderer.Icon[] cachedIcons;

    public static void initialize() {
        if (initialized) return;
        initialized = true;

        ClientLifecycleEvents.CLIENT_STARTED.register(WindowPlayerHeadFeature::onClientStarted);

//#if MC >= 260300
//$$         ClientTickEvents.END_CLIENT_TICK.register(WindowPlayerHeadFeature::onClientTick);
//$$         ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
//$$                 client.execute(() -> {
//$$                     startupRefreshPending = false;
//$$                     applyCachedIcon(client);
//$$                 }));
//#endif
    }

//#if MC >= 260300
//$$     /**
//$$      * Waits until the startup overlay is gone before refreshing the taskbar icon.
//$$      * 等待启动遮罩消失后，再刷新任务栏图标。
//$$      */
//$$     private static void onClientTick(Minecraft client) {
//$$         if (!startupRefreshPending) return;
//$$         if (!Configs.Visual.PLAYER_HEAD_WINDOW_ICON.getBooleanValue()) {
//$$             startupRefreshPending = false;
//$$             return;
//$$         }
//$$         if (cachedIcons == null || client.gui.overlay() != null || (MinecraftCompat.screen(client) == null && client.player == null)) return;
//$$
//$$         startupRefreshPending = false;
//$$         applyCachedIcon(client);
//$$     }
//#endif

    private static void onClientStarted(Minecraft client) {
        if (!Configs.Visual.PLAYER_HEAD_WINDOW_ICON.getBooleanValue()) return;

        UUID id = MinecraftCompat.userProfileId(client);
        if (id == null) return;

        Path gameDir = FabricLoader.getInstance().getGameDir();
        PlayerSkinDownloader.resolve(gameDir, id)
                .thenApply(path -> path == null ? null : PlayerHeadRenderer.renderIcons(path))
                .thenAccept(icons -> {
                    if (icons == null) return;

                    cachedIcons = icons;
                    client.execute(() -> {
                        if (!Configs.Visual.PLAYER_HEAD_WINDOW_ICON.getBooleanValue()) return;
                        applyCachedIcon(client);
//#if MC >= 260300
//$$                         startupRefreshPending = true;
//#endif
                    });
                });
    }

    /**
     * Applies the already-rendered icons without downloading or rendering the skin again.
     * 复用已生成的图标，不重新下载或绘制皮肤。
     */
    private static void applyCachedIcon(Minecraft client) {
        if (!Configs.Visual.PLAYER_HEAD_WINDOW_ICON.getBooleanValue()) return;

        PlayerHeadRenderer.Icon[] icons = cachedIcons;
        if (icons == null) return;

        WindowIcon.set(client, icons);
    }

    private WindowPlayerHeadFeature() {}
}
