package ddstweak.feature.silentautoeat;

import java.util.HashMap;
import java.util.Map;

/**
 * Bounded local retry policy; it never acknowledges inventory or server use.
 * 有界本地重试策略，不作为物品交换或服务端进食确认。
 */
final class AutoEatRetry {
    private final Map<String,Long> blocked = new HashMap<>();
    private long nextAttempt;

    boolean ready(long tick) {
        blocked.values().removeIf(deadline -> tick >= deadline);
        return tick >= nextAttempt;
    }

    boolean allows(String foodId,long tick) {
        Long deadline = blocked.get(foodId);
        return deadline == null || tick >= deadline;
    }

    void noCandidate(long tick) {
        nextAttempt = Math.max(nextAttempt,tick+10);
    }

    void failed(String foodId,long tick) {
        blocked.put(foodId,tick+100);
        noCandidate(tick);
    }

    void reset() {
        blocked.clear();
        nextAttempt = 0;
    }
}
