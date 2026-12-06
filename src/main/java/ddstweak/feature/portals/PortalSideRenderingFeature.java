package ddstweak.feature.portals;

import ddstweak.config.Configs;
import ddstweak.config.DdsTweakConfigPaths;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;

/**
 * Owns the live settings and reload lifecycle for portal side rendering.
 * 管理传送门侧面渲染配置及资源重载生命周期。
 *
 * Nether Portal geometry is baked during model loading, so toggling it requires a resource reload.
 * 下界门几何在模型加载时生成，因此切换开关需要重载资源。
 * End Portal visibility is checked by its block-entity renderer and updates immediately.
 * 末地门可见性由方块实体渲染器判断，切换后立即生效。
 */
public final class PortalSideRenderingFeature {
    private static boolean initialized;
    private static NetherPortalReloadGate reloadGate;

    private PortalSideRenderingFeature() {
    }

    /**
     * Read the persisted model option before either model adapter or the reload listener is registered.
     * 在模型适配器和重载监听注册之前，先恢复持久化的模型选项。
     */
    public static void preloadNetherPortalSetting() {
        NetherPortalStartupConfig.load(DdsTweakConfigPaths.settings(),
                Configs.Visual.NETHER_PORTAL_SIDE_RENDERING::setValueFromJsonElement);
    }

    public static void initialize() {
        if (initialized) {
            return;
        }

        initialized = true;
        reloadGate = new NetherPortalReloadGate(isNetherPortalSideRenderingEnabled());
        Configs.Visual.NETHER_PORTAL_SIDE_RENDERING.setValueChangeCallback(config -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft != null) minecraft.execute(() -> {
                reloadGate.request(isNetherPortalSideRenderingEnabled());
                reloadIfNeeded(minecraft);
            });
        });
    }

    private static void reloadIfNeeded(Minecraft minecraft) {
        if (!reloadGate.begin()) return;
        minecraft.reloadResourcePacks().whenComplete((ignored, error) -> minecraft.execute(() -> {
            reloadGate.finish();
            reloadIfNeeded(minecraft);
        }));
    }

    public static boolean shouldRenderExposedEndPortalFace(Direction direction, boolean adjacentEndPortal,
            boolean adjacentSolidRender) {
        return direction != Direction.UP && !adjacentEndPortal && !adjacentSolidRender;
    }

    public static boolean isNetherPortalSideRenderingEnabled() {
        return Configs.Visual.NETHER_PORTAL_SIDE_RENDERING.getBooleanValue();
    }

    public static boolean isEndPortalSideRenderingEnabled() {
        return Configs.Visual.END_PORTAL_SIDE_RENDERING.getBooleanValue();
    }
}
