package ddstweak.feature.minihudpreview;

import ddstweak.config.Configs;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reuses MiniHUD's own inventory renderer while its global HUD toggle is off.
 * 在 MiniHUD 总渲染关闭时复用其原生容器预览，不接管容器数据。
 */
public final class MiniHudIndependentPreview {
    private static final Logger LOGGER = LoggerFactory.getLogger("DDS Tweak/MiniHUD Preview");
    private static Object mainToggle, previewEnabled, previewHotkey, handler;
    private static Method mainValue, previewValue, getKeybind, keyHeld, renderContext;
    private static boolean initialized, unavailable;

    private MiniHudIndependentPreview() {}

    public static boolean shouldRender(boolean dtEnabled, boolean mainEnabled,
                                       boolean previewAllowed, boolean shortcutHeld) {
        return dtEnabled && !mainEnabled && previewAllowed && shortcutHeld;
    }

    /**
     * Called from all return paths of MiniHUD's GUI callback, including its early return.
     * 从 MiniHUD GUI 回调的所有返回点调用，包括总开关关闭的提前返回。
     */
    public static void render(Object graphics, Object profiler, Object minecraft) {
        if (!Configs.Visual.MINIHUD_INDEPENDENT_INVENTORY_PREVIEW.getBooleanValue() || unavailable) return;
        try {
            if (!initialized) initialize(graphics, profiler, minecraft);
            boolean main = (Boolean) mainValue.invoke(mainToggle);
            boolean preview = (Boolean) previewValue.invoke(previewEnabled);
            if (main || !preview) return;
            Object keybind = getKeybind.invoke(previewHotkey);
            if (!shouldRender(true, main, preview, (Boolean) keyHeld.invoke(keybind))) return;
            if (minecraft == null) renderContext.invoke(handler, graphics, profiler);
            else renderContext.invoke(handler, graphics, profiler, minecraft);
        } catch (ReflectiveOperationException | LinkageError | IllegalArgumentException ex) {
            // A mismatched optional MiniHUD must not break HUD rendering on every frame.
            // 可选 MiniHUD 接口不兼容时停止兼容调用，避免每帧抛错。
            unavailable = true;
            LOGGER.warn("MiniHUD independent inventory preview disabled: incompatible MiniHUD API", ex);
        }
    }

    private static void initialize(Object graphics, Object profiler, Object minecraft)
            throws ReflectiveOperationException {
        ClassLoader loader = MiniHudIndependentPreview.class.getClassLoader();
        Class<?> generic = Class.forName("fi.dy.masa.minihud.config.Configs$Generic", false, loader);
        mainToggle = field(generic, "MAIN_RENDERING_TOGGLE");
        previewEnabled = field(generic, "INVENTORY_PREVIEW_ENABLED");
        mainValue = mainToggle.getClass().getMethod("getBooleanValue");
        previewValue = previewEnabled.getClass().getMethod("getBooleanValue");

        // MiniHUD moved the preview hotkey from Configs.Generic to Hotkeys in 26.3.
        // 26.3 将预览快捷键从 Configs.Generic 迁移到了 Hotkeys。
        try {
            Class<?> hotkeys = Class.forName("fi.dy.masa.minihud.config.Hotkeys", false, loader);
            previewHotkey = field(hotkeys, "INVENTORY_PREVIEW");
        } catch (ClassNotFoundException | NoSuchFieldException ex) {
            previewHotkey = field(generic, "INVENTORY_PREVIEW");
        }
        getKeybind = previewHotkey.getClass().getMethod("getKeybind");
        Object keybind = getKeybind.invoke(previewHotkey);
        keyHeld = keybind.getClass().getMethod("isKeybindHeld");

        Class<?> overlay = Class.forName("fi.dy.masa.minihud.renderer.InventoryOverlayHandler", false, loader);
        handler = overlay.getMethod("getInstance").invoke(null);
        int parameterCount = minecraft == null ? 2 : 3;
        for (Method method : overlay.getMethods()) {
            Class<?>[] parameters = method.getParameterTypes();
            if (!method.getName().equals("getRenderContext") || parameters.length != parameterCount) continue;
            if (!parameters[0].isInstance(graphics) || !parameters[1].isInstance(profiler)) continue;
            if (minecraft != null && !parameters[2].isInstance(minecraft)) continue;
            renderContext = method;
            break;
        }
        if (renderContext == null) throw new NoSuchMethodException("MiniHUD InventoryOverlayHandler.getRenderContext");
        initialized = true;
    }

    private static Object field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getField(name);
        return field.get(null);
    }
}
