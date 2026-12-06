package ddstweak.feature.litematicareplace;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.concurrent.TimeUnit;

/**
 * Bounded, best-effort command feedback accounting; vanilla has no response IDs.
 * 有限时间内的命令反馈计数；原版不存在请求回执 ID。
 */
public final class FillFeedbackWindow {
    public static final long WINDOW_NANOS = TimeUnit.SECONDS.toNanos(3);
    private final boolean hideSuccess;
    private long lastSent;
    private int sent, pending, noMatch, successes;
    private boolean invalid, finished;

    public FillFeedbackWindow(boolean hideSuccess) {
        this.hideSuccess = hideSuccess;
    }

    public boolean hidesSuccess() {
        return hideSuccess;
    }

    public void sent(long now) {
        if (invalid || finished) return;
        if (expired(now)) pending = 0;
        lastSent = now;
        sent++;
        pending++;
    }

    /**
     * Vanilla sendFailure wraps its message in an empty, styled parent.
     * Accept only a bare translation or that single-child envelope, never arbitrary mixed text.
     * 原版失败消息有一层空文本包装；仅识别完整的单条翻译消息。
     */
    public static String responseKey(Component message) {
        if (message.getContents().equals(Component.empty().getContents()) && message.getSiblings().size() == 1) {
            message = message.getSiblings().getFirst();
        }
        if (!message.getSiblings().isEmpty() || !(message.getContents() instanceof TranslatableContents text)) return "";
        if ("commands.fill.failed".equals(text.getKey()) && text.getArgs().length == 0) return text.getKey();
        if ("commands.fill.success".equals(text.getKey()) && text.getArgs().length == 1) return text.getKey();
        return "";
    }

    /** Hide exact no-change feedback; hide success only if requested by the native feedback preference. */
    public boolean receive(String key, long now) {
        if (invalid || pending == 0 || expired(now)) return false;
        if ("commands.fill.failed".equals(key)) {
            pending--;
            noMatch++;
            return true;
        }
        if ("commands.fill.success".equals(key)) {
            pending--;
            successes++;
            return hideSuccess;
        }
        return false;
    }

    public void invalidate() {
        invalid = true;
        pending = 0;
    }

    public boolean invalid() {
        return invalid;
    }

    public void finish() {
        finished = true;
    }

    public boolean expired(long now) {
        return sent == 0 || now - lastSent >= WINDOW_NANOS;
    }

    public boolean readyToClose(long now) {
        return finished && (invalid || pending == 0 || expired(now));
    }

    public int sentCount() { return sent; }
    public int noMatchCount() { return noMatch; }
    public int successCount() { return successes; }
}
