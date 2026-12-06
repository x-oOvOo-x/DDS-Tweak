package ddstweak.feature.portals;

/**
 * Coalesces configuration notifications on the client thread.
 * 合并客户端线程上的重复配置通知，避免重复资源重载。
 */
final class NetherPortalReloadGate {
    private boolean desired;
    private boolean started;
    private boolean running;

    NetherPortalReloadGate(boolean initialValue) {
        desired = started = initialValue;
    }

    void request(boolean value) {
        desired = value;
    }

    boolean begin() {
        if (running || desired == started) return false;
        started = desired;
        running = true;
        return true;
    }

    void finish() {
        running = false;
    }
}
