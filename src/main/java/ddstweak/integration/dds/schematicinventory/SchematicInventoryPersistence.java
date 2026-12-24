package ddstweak.integration.dds.schematicinventory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ddstweak.config.DdsTweakJsonFiles;
import ddstweak.platform.malilib.MalilibCompat;
import ddstweak.platform.minecraft.MinecraftCompat;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import net.minecraft.client.Minecraft;

/**
 * Singleplayer-only persistence for historical physical-container observations.
 * Multiplayer observations remain connection-local until a stable backend identity exists.
 * 仅持久化单人世界的历史物理容器观测；多人缓存仍只属于当前连接。
 */
final class SchematicInventoryPersistence {
    private static final Logger LOGGER = LogManager.getLogger("DDS Tweak");
    private static final int FORMAT = 2;
    private static final long SAVE_INTERVAL_NANOS = 30_000_000_000L;
    private static final long PRUNE_INTERVAL_NANOS = 60_000_000_000L;
    private static final long MAX_FILE_BYTES = 32L * 1024 * 1024;

    private static Profile activeProfile;
    private static long savedRevision = -1;
    private static long lastSaveNanos;
    private static long lastPruneNanos;
    private static boolean writesBlocked;

    private SchematicInventoryPersistence() {}

    static boolean tick(Minecraft mc, InventoryObservationIndex index) {
        if (mc == null || mc.getSingleplayerServer() == null) {
            if (activeProfile == null) return false;
            IntegratedServerInventoryScanner.reset();
            detach(index);
            return true;
        }
        if (mc.player == null) return false;

        String worldKey = MinecraftCompat.singleplayerWorldKey(mc);
        UUID playerId = MinecraftCompat.userProfileId(mc);
        if (worldKey == null || playerId == null) return false;

        String worldId = worldId(worldKey);
        Path path = MalilibCompat.configDirectory().resolve("dds-tweak")
                .resolve("schematic-inventory").resolve(worldId).resolve(playerId + ".json");
        boolean profileChanged = activeProfile == null || !activeProfile.path.equals(path);
        if (profileChanged) {
            if (activeProfile != null) {
                IntegratedServerInventoryScanner.reset();
                detach(index);
            } else index.clear();

            activeProfile = new Profile(path, worldId, playerId.toString());
            writesBlocked = false;
            long nowNanos = System.nanoTime();
            try {
                boolean needsRewrite = load(path, worldId, playerId.toString(), index,
                        nowNanos, System.currentTimeMillis());
                savedRevision = needsRewrite ? index.revision() - 1 : index.revision();
                lastSaveNanos = needsRewrite ? nowNanos - SAVE_INTERVAL_NANOS : nowNanos;
                lastPruneNanos = nowNanos;
            } catch (IOException | RuntimeException error) {
                // Never replace a corrupt, unsupported, or identity-mismatched cache automatically.
                writesBlocked = true;
                savedRevision = index.revision();
                lastSaveNanos = nowNanos;
                lastPruneNanos = nowNanos;
                LOGGER.warn("Unable to load schematic inventory history; persistence is disabled for this world profile.", error);
            }
        }

        long nowNanos = System.nanoTime();
        if (nowNanos - lastPruneNanos >= PRUNE_INTERVAL_NANOS) {
            index.pruneExpired(nowNanos);
            lastPruneNanos = nowNanos;
        }
        if (!writesBlocked && index.revision() != savedRevision
                && nowNanos - lastSaveNanos >= SAVE_INTERVAL_NANOS) {
            saveCurrent(index, nowNanos);
        }
        return profileChanged;
    }

    static void detach(InventoryObservationIndex index) {
        if (activeProfile == null) return;
        if (!writesBlocked && index.revision() != savedRevision)
            saveCurrent(index, System.nanoTime());
        activeProfile = null;
        savedRevision = -1;
        lastSaveNanos = 0;
        lastPruneNanos = 0;
        writesBlocked = false;
        index.clear();
    }

    static String worldId(String worldKey) {
        if (worldKey == null || worldKey.isEmpty()) throw new IllegalArgumentException("Missing world identity");
        return UUID.nameUUIDFromBytes(("dds-tweak-schematic-inventory:" + worldKey)
                .getBytes(StandardCharsets.UTF_8)).toString();
    }

    static long save(Path path, String worldId, String playerId, InventoryObservationIndex index,
                     long nowNanos, long nowMillis) throws IOException {
        InventoryObservationIndex.PersistentSnapshot snapshot = index.persistentSnapshot(nowNanos, nowMillis);
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("worldId", worldId);
        root.addProperty("playerId", playerId);
        root.addProperty("savedAt", nowMillis);

        JsonArray observations = new JsonArray();
        for (InventoryObservationIndex.PersistedObservation observation : snapshot.observations()) {
            JsonObject item = new JsonObject();
            item.addProperty("dimension", observation.dimension());
            item.addProperty("x", observation.x());
            item.addProperty("y", observation.y());
            item.addProperty("z", observation.z());
            item.addProperty("observedAt", observation.observedAtMillis());
            item.addProperty("source", observation.source().name());
            JsonObject counts = new JsonObject();
            for (Map.Entry<String, Long> entry : observation.counts().entrySet())
                counts.addProperty(entry.getKey(), entry.getValue());
            item.add("items", counts);
            observations.add(item);
        }
        root.add("observations", observations);

        byte[] bytes = DdsTweakJsonFiles.prettyPrint(root).getBytes(StandardCharsets.UTF_8);
        // Preserve large legacy caches when whitespace alone would exceed the existing limit.
        if (bytes.length > MAX_FILE_BYTES) bytes = root.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_FILE_BYTES) throw new IOException("Schematic inventory cache exceeds the file size limit");

        Path parent = path.getParent();
        if (parent == null) throw new IOException("Schematic inventory cache has no parent directory");
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, ".schematic-inventory-", ".tmp");
        try {
            Files.write(temporary, bytes);
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            try { Files.deleteIfExists(temporary); }
            catch (IOException ignored) {}
        }
        return snapshot.revision();
    }

    /**
     * Load and validate the entire file before mutating the in-memory index.
     * Returns true when expired/future-dated records were discarded and the file should be rewritten.
     */
    static boolean load(Path path, String worldId, String playerId, InventoryObservationIndex index,
                        long nowNanos, long nowMillis) throws IOException {
        if (!Files.exists(path)) return false;
        long size = Files.size(path);
        if (size < 2 || size > MAX_FILE_BYTES)
            throw new IOException("Invalid schematic inventory cache size");

        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement parsed = new JsonParser().parse(reader);
            if (parsed == null || !parsed.isJsonObject())
                throw new IOException("Invalid schematic inventory cache root");
            JsonObject root = parsed.getAsJsonObject();
            int format = requiredInt(root, "format");
            if ((format != 1 && format != FORMAT)
                    || !worldId.equals(requiredString(root, "worldId"))
                    || !playerId.equals(requiredString(root, "playerId"))
                    || requiredLong(root, "savedAt") <= 0)
                throw new IOException("Schematic inventory cache identity or format mismatch");

            JsonElement saved = root.get("observations");
            if (saved == null || !saved.isJsonArray())
                throw new IOException("Missing schematic inventory observations");
            JsonArray array = saved.getAsJsonArray();
            if (array.size() > InventoryObservationIndex.MAX_CONTAINERS)
                throw new IOException("Too many schematic inventory observations");

            List<InventoryObservationIndex.PersistedObservation> observations = new ArrayList<>(array.size());
            Set<String> positions = new HashSet<>();
            int totalEntries = 0;
            for (JsonElement element : array) {
                if (!element.isJsonObject()) throw new IOException("Invalid schematic inventory observation");
                JsonObject item = element.getAsJsonObject();
                String dimension = requiredString(item, "dimension");
                int x = requiredInt(item, "x"), y = requiredInt(item, "y"), z = requiredInt(item, "z");
                long observedAt = requiredLong(item, "observedAt");
                if (!dimension.matches("[a-z0-9._-]+:[a-z0-9/._-]+") || dimension.length() > 128
                        || x < -30000000 || x > 30000000 || z < -30000000 || z > 30000000
                        || y < -2048 || y > 2047 || observedAt <= 0
                        || !positions.add(dimension + "," + x + "," + y + "," + z))
                    throw new IOException("Invalid or duplicate schematic inventory position");

                JsonElement savedItems = item.get("items");
                if (savedItems == null || !savedItems.isJsonObject())
                    throw new IOException("Invalid schematic inventory item map");
                JsonObject itemObject = savedItems.getAsJsonObject();
                if (itemObject.size() > InventoryObservationIndex.MAX_ITEMS_PER_CONTAINER)
                    throw new IOException("Too many items in schematic inventory observation");

                Map<String, Long> counts = new LinkedHashMap<>();
                for (Map.Entry<String, JsonElement> entry : itemObject.entrySet()) {
                    String itemId = entry.getKey();
                    long count = requiredLong(entry.getValue());
                    if (itemId.length() > 128 || !itemId.matches("[a-z0-9._-]+:[a-z0-9/._-]+")
                            || count < 0 || count > Integer.MAX_VALUE)
                        throw new IOException("Invalid schematic inventory item count");
                    if (count != 0) {
                        counts.put(itemId, count);
                        totalEntries++;
                    }
                }
                if (totalEntries > InventoryObservationIndex.MAX_ITEM_ENTRIES)
                    throw new IOException("Too many schematic inventory item entries");
                SchematicInventorySnapshot.Source source = format == 1
                        ? SchematicInventorySnapshot.Source.UNKNOWN
                        : parseSource(requiredString(item, "source"));
                observations.add(new InventoryObservationIndex.PersistedObservation(
                        dimension, x, y, z, counts, observedAt, source));
            }

            int restored = index.restorePersistent(observations, nowNanos, nowMillis);
            return format != FORMAT || restored != observations.size();
        } catch (IOException error) {
            throw error;
        } catch (RuntimeException error) {
            throw new IOException("Invalid schematic inventory cache; original file retained", error);
        }
    }

    private static void saveCurrent(InventoryObservationIndex index, long nowNanos) {
        Profile profile = activeProfile;
        if (profile == null) return;
        try {
            savedRevision = save(profile.path, profile.worldId, profile.playerId, index,
                    nowNanos, System.currentTimeMillis());
        } catch (IOException error) {
            LOGGER.warn("Unable to save schematic inventory history; the previous cache file was retained.", error);
        } finally {
            lastSaveNanos = nowNanos;
            lastPruneNanos = nowNanos;
        }
    }

    private static SchematicInventorySnapshot.Source parseSource(String value) throws IOException {
        try {
            SchematicInventorySnapshot.Source source = SchematicInventorySnapshot.Source.valueOf(value);
            if (source == SchematicInventorySnapshot.Source.CDA
                    || source == SchematicInventorySnapshot.Source.HISTORICAL)
                throw new IllegalArgumentException("Not a physical observation source");
            return source;
        } catch (IllegalArgumentException error) {
            throw new IOException("Invalid schematic inventory observation source", error);
        }
    }

    private static String requiredString(JsonObject object, String key) throws IOException {
        JsonElement value = object.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IOException("Invalid schematic inventory cache field: " + key);
        return value.getAsString();
    }

    private static int requiredInt(JsonObject object, String key) throws IOException {
        try {
            return Math.toIntExact(requiredLong(object, key));
        } catch (ArithmeticException error) {
            throw new IOException("Invalid schematic inventory cache field: " + key, error);
        }
    }

    private static long requiredLong(JsonObject object, String key) throws IOException {
        JsonElement value = object.get(key);
        if (value == null) throw new IOException("Missing schematic inventory cache field: " + key);
        return requiredLong(value);
    }

    private static long requiredLong(JsonElement value) throws IOException {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber())
            throw new IOException("Invalid numeric value in schematic inventory cache");
        String text = value.getAsString();
        if (!text.matches("-?[0-9]{1,19}"))
            throw new IOException("Invalid integer in schematic inventory cache");
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException error) {
            throw new IOException("Integer out of range in schematic inventory cache", error);
        }
    }

    private static final class Profile {
        final Path path;
        final String worldId;
        final String playerId;

        Profile(Path path, String worldId, String playerId) {
            this.path = path;
            this.worldId = worldId;
            this.playerId = playerId;
        }
    }
}
