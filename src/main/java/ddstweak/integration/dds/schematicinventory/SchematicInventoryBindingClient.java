package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialSourceCatalog;
import ddstweak.platform.malilib.MalilibCompat;
import ddstweak.platform.minecraft.MinecraftCompat;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * World-scoped binding access. Persist only when the world identity is known.
 * 投影绑定按世界会话隔离；只有确认持久身份时才写入磁盘。
 */
public final class SchematicInventoryBindingClient {
    private static final Logger LOGGER = LogManager.getLogger("DDS Tweak");
    private static final Session SESSION = new Session();

    private SchematicInventoryBindingClient() {}

    public static SchematicInventoryBinding get(Minecraft mc, UUID placementId) {
        return prepare(mc) ? SESSION.get(placementId) : null;
    }

    /**
     * A null or unavailable catalog is not evidence that any area was deleted.
     * 仅使用成功加载的完整材料目录清理旧引用，不把临时不可用当作删除。
     */
    static void reconcile(Minecraft mc, MaterialSourceCatalog catalog) {
        if (catalog == null || !prepare(mc)) return;
        Set<String> existingIds = new HashSet<>();
        for (var area : catalog.areas()) existingIds.add(area.id);
        if (SESSION.pruneMissingAreas(existingIds)) SchematicInventoryData.clearMaterialDemand();
    }

    public static boolean edit(Minecraft mc, UUID placementId, SchematicInventoryBinding binding) {
        return editAll(mc, Collections.singletonMap(placementId, binding));
    }

    /**
     * Save all changed placements with one atomic profile replacement.
     * 一次性保存所有投影修改，避免部分更新。
     */
    public static boolean editAll(Minecraft mc, Map<UUID, SchematicInventoryBinding> bindings) {
        if (!prepare(mc) || !SESSION.editAll(bindings)) return false;
        if (!bindings.isEmpty()) SchematicInventoryData.clearMaterialDemand();
        return true;
    }

    public static SchematicInventoryBindingStore.Highlight highlight(Minecraft mc) {
        return prepare(mc) ? SESSION.highlight() : null;
    }

    public static boolean rememberHighlight(Minecraft mc, SchematicInventoryBindingStore.Highlight value) {
        return prepare(mc) && SESSION.rememberHighlight(value, System.nanoTime());
    }

    public static boolean isPersistent(Minecraft mc) {
        return prepare(mc) && SESSION.isPersistent();
    }

    public static void reset() {
        SESSION.reset();
    }

    private static boolean prepare(Minecraft mc) {
        if (mc == null || mc.level == null || mc.player == null || mc.getConnection() == null) {
            reset();
            return false;
        }
        UUID playerId = MinecraftCompat.userProfileId(mc);
        if (playerId == null) {
            reset();
            return false;
        }
        String world = MinecraftCompat.singleplayerWorldKey(mc);
        String server = mc.getCurrentServer() == null ? null : mc.getCurrentServer().ip;
        Path file = profilePath(MalilibCompat.configDirectory(), world, server,
                mc.level.dimension().identifier().toString(), playerId);
        return SESSION.open(mc.getConnection(), mc.level, playerId, file);
    }

    /**
     * Single-server multiplayer scope: server address and dimension identify a binding profile.
     * 单服模式下按服务器地址、维度及玩家隔离绑定，不处理代理子服身份。
     */
    static Path profilePath(Path config, String singleplayerWorld, String server, String dimension, UUID player) {
        if (singleplayerWorld != null)
            return SchematicInventoryBindingStore.profilePath(config, "singleplayer", singleplayerWorld, player);
        if (server == null || server.isBlank() || dimension == null || dimension.isBlank()) return null;
        return SchematicInventoryBindingStore.profilePath(config, "multiplayer:" + server, dimension, player);
    }

    static final class Session {
        private Object connection, level;
        private UUID player;
        private Path file;
        private SchematicInventoryBindingStore store;
        private static final long SAVE_RETRY_NANOS = 5_000_000_000L;
        private long nextHighlightAttempt;
        private Set<String> reconciledIds;
        private long nextReconcileAttempt;

        boolean open(Object connection, Object level, UUID player, Path file) {
            Objects.requireNonNull(connection);
            Objects.requireNonNull(level);
            Objects.requireNonNull(player);
            if (this.connection == connection && this.level == level && player.equals(this.player)
                    && Objects.equals(this.file, file)) return store != null;
            reset();
            this.connection = connection;
            this.level = level;
            this.player = player;
            this.file = file;
            try {
                store = file == null ? new SchematicInventoryBindingStore()
                        : SchematicInventoryBindingStore.load(file);
                return true;
            } catch (IOException error) {
                // A broken profile remains unavailable; do not silently restore automatic binding.
                // 损坏的存档保持不可用，不自动回退至同名关联。
                return false;
            }
        }

        SchematicInventoryBindingStore.Highlight highlight() {
            return store == null ? null : store.highlight();
        }

        boolean rememberHighlight(SchematicInventoryBindingStore.Highlight value, long now) {
            if (store == null) return false;
            SchematicInventoryBindingStore next = store.withHighlight(value);
            if (next == store) return true;
            if (nextHighlightAttempt != 0 && now - nextHighlightAttempt < 0) return false;
            try {
                if (file != null) next.save(file);
                store = next;
                nextHighlightAttempt = 0;
                return true;
            } catch (IOException error) {
                // The next tick supplies the latest focus. Log only once per failure streak.
                if (nextHighlightAttempt == 0)
                    LOGGER.warn("Cannot save schematic highlight, will retry in 5 seconds", error);
                nextHighlightAttempt = now + SAVE_RETRY_NANOS;
                return false;
            }
        }

        boolean isPersistent() {
            return store != null && file != null;
        }

        SchematicInventoryBinding get(UUID placementId) {
            return store == null ? null : store.get(placementId);
        }

        boolean pruneMissingAreas(Set<String> existingIds) {
            if (store == null || existingIds == null || existingIds.equals(reconciledIds)) return false;
            long now = System.nanoTime();
            if (nextReconcileAttempt != 0 && now - nextReconcileAttempt < 0) return false;
            SchematicInventoryBindingStore next = store.withoutMissingAreas(existingIds);
            if (next == store) {
                reconciledIds = Set.copyOf(existingIds);
                return false;
            }
            try {
                if (file != null) next.save(file);
                store = next;
                reconciledIds = Set.copyOf(existingIds);
                nextReconcileAttempt = 0;
                return true;
            } catch (IOException error) {
                // Preserve the old binding on disk failure and retry at a bounded rate.
                // 保存失败保留原有绑定，限频重试。
                nextReconcileAttempt = now + SAVE_RETRY_NANOS;
                return false;
            }
        }

        boolean edit(UUID placementId, SchematicInventoryBinding binding) {
            return editAll(Collections.singletonMap(placementId, binding));
        }

        boolean editAll(Map<UUID, SchematicInventoryBinding> bindings) {
            if (store == null || bindings == null) return false;
            if (bindings.isEmpty()) return true;
            try {
                SchematicInventoryBindingStore next = store.withBindings(bindings);
                if (file != null) next.save(file);
                store = next;
                reconciledIds = null;
                nextReconcileAttempt = 0;
                return true;
            } catch (IOException | IllegalArgumentException | NullPointerException error) {
                return false;
            }
        }

        void reset() {
            connection = null;
            level = null;
            player = null;
            file = null;
            store = null;
            nextHighlightAttempt = 0;
            reconciledIds = null;
            nextReconcileAttempt = 0;
        }
    }
}
