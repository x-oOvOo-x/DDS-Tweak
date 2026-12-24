package ddstweak.integration.dds.schematicinventory;

import java.util.UUID;

/**
 * One-use handoff of immutable menu provenance from the integrated server to the client.
 * 集成服务端向客户端一次性交接不可变菜单来源。
 */
final class SchematicInventoryMenuOpening<T> {
    static final long MAX_AGE = 5_000_000_000L;
    private record Opening<T>(Object server, UUID player, String dimension, int menuId, int slots,
                              T value, long time) {}
    private Opening<T> pending;

    synchronized void publish(Object server, UUID player, String dimension, int menuId, int slots,
                              T value, long now) {
        pending = new Opening<>(server, player, dimension, menuId, slots, value, now);
    }

    synchronized T take(Object server, UUID player, String dimension, int menuId, int slots, long now) {
        expire(now);
        Opening<T> opening = pending;
        if (opening == null || opening.server() != server || !opening.player().equals(player)
                || !opening.dimension().equals(dimension) || opening.menuId() != menuId
                || opening.slots() != slots) return null;
        pending = null;
        return opening.value();
    }

    synchronized void expire(long now) {
        if (pending != null && now - pending.time() >= MAX_AGE) pending = null;
    }

    synchronized void clear() {
        pending = null;
    }
}
