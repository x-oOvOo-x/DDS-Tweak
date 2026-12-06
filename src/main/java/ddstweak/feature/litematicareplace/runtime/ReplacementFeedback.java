package ddstweak.feature.litematicareplace.runtime;

import ddstweak.config.Configs;
import ddstweak.feature.litematicareplace.FillFeedbackWindow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Filters only feedback attributable to an enhanced vanilla Fill sending window.
 * 仅过滤增强原版 Fill 命令发送窗口内的反馈；无法严格关联无 ID 的回执。
 */
public final class ReplacementFeedback {
    private static final Logger LOGGER = LoggerFactory.getLogger("DDS Tweak/LitematicaReplace");
    private static final ThreadLocal<Dispatch> DISPATCH = new ThreadLocal<>();
    private static ClientPacketListener connection;
    private static ClientLevel level;
    private static FillFeedbackWindow active;
    private static long foreignAt;
    private static boolean foreignSeen;

    private ReplacementFeedback() {}

    static void sendOwned(FillFeedbackWindow window, ClientPacketListener listener, String command,
                          Runnable send) {
        Dispatch previous = DISPATCH.get();
        DISPATCH.set(new Dispatch(window, listener, command));
        try {
            send.run();
        } finally {
            if (previous == null) DISPATCH.remove();
            else DISPATCH.set(previous);
        }
    }

    public static synchronized void outgoing(ClientPacketListener listener, String command) {
        Minecraft mc = Minecraft.getInstance();
        if (listener != mc.getConnection() || mc.level == null) return;
        synchronizeSession(mc);
        long now = System.nanoTime();
        Dispatch dispatch = DISPATCH.get();
        if (dispatch == null || dispatch.connection() != listener || !dispatch.command().equals(command)) {
            foreignSeen = true;
            foreignAt = now;
            if (active != null && !active.invalid()) {
                LOGGER.debug("Fill feedback filtering disabled: unrelated command sent");
                active.invalidate();
            }
            return;
        }
        if (!enabled()) return;
        FillFeedbackWindow window = dispatch.window();
        if (window.invalid()) return;
        if (active != null && active != window) {
            // Never merge responses from different enhanced tasks.
            // 不混合多个增强任务的无 ID 反馈。
            if (active.readyToClose(now)) close();
            else {
                LOGGER.debug("Fill feedback filtering disabled: overlapping enhanced tasks");
                active.invalidate();
                window.invalidate();
                foreignSeen = true;
                foreignAt = now;
                return;
            }
        }
        if (foreignSeen && now - foreignAt < FillFeedbackWindow.WINDOW_NANOS) {
            LOGGER.debug("Fill feedback filtering disabled: recent unrelated command");
            window.invalidate();
            return;
        }
        if (window.sentCount() == 0) LOGGER.debug("Fill feedback tracking started");
        active = window;
        window.sent(now);
    }

    public static synchronized boolean incoming(ClientPacketListener listener, Component message) {
        Minecraft mc = Minecraft.getInstance();
        if (listener != mc.getConnection() || mc.level == null) return false;
        synchronizeSession(mc);
        if (active == null || !enabled()) return false;
        String key = FillFeedbackWindow.responseKey(message);
        if (key.isEmpty()) return false;
        return active.receive(key, System.nanoTime());
    }

    static synchronized void finish(FillFeedbackWindow window) {
        window.finish();
        if (active != window) LOGGER.debug("Fill feedback task ended without active tracking: sent={}, ambiguous={}",
                window.sentCount(), window.invalid());
    }

    public static synchronized void tick(Minecraft mc) {
        synchronizeSession(mc);
        if (!enabled()) {
            if (active != null) active.invalidate();
            active = null;
            return;
        }
        if (active != null && active.readyToClose(System.nanoTime())) close();
    }

    public static synchronized void reset() {
        if (active != null) active.invalidate();
        active = null;
        connection = null;
        level = null;
        foreignSeen = false;
    }

    private static void synchronizeSession(Minecraft mc) {
        if (connection != mc.getConnection() || level != mc.level || mc.player == null) {
            reset();
            connection = mc.getConnection();
            level = mc.level;
        }
    }

    private static boolean enabled() {
        return Configs.Tweaks.LITEMATICA_REPLACE_PRESERVE_STATE.getBooleanValue();
    }

    private static void close() {
        FillFeedbackWindow window = active;
        active = null;
        LOGGER.debug("Fill feedback: sent={}, suppressedNoMatch={}, observedSuccess={}, hideSuccess={}, ambiguous={}",
                window.sentCount(), window.noMatchCount(), window.successCount(), window.hidesSuccess(), window.invalid());
    }

    private record Dispatch(FillFeedbackWindow window, ClientPacketListener connection, String command) {}
}
