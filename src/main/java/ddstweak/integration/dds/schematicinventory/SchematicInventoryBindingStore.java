package ddstweak.integration.dds.schematicinventory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ddstweak.config.DdsTweakJsonFiles;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Independent placement binding storage; no material-area catalog mutations.
 * 独立保存投影绑定，不修改共享材料选区或取材配置。
 */
public final class SchematicInventoryBindingStore {
    private static final int FORMAT = 1;
    private static final int MAX_BINDINGS = 4096;
    private static final long MAX_BYTES = 8L * 1024 * 1024;
    private static final SchematicInventoryBinding DEFAULT =
            new SchematicInventoryBinding(SchematicInventoryBinding.Mode.AUTO, Collections.emptyList());

    private final Map<UUID, SchematicInventoryBinding> bindings;
    private final Highlight highlight;

    /** Last valid material demand; not a persisted inventory or location result. */
    public record Highlight(UUID placement, List<String> materials, String focus) {
        public Highlight {
            Objects.requireNonNull(placement);
            if (materials == null || materials.size() > 8192) throw new IllegalArgumentException("Invalid highlight materials");
            var ids = new java.util.TreeSet<String>();
            for (String id : materials) {
                if (id == null || id.length() > 128 || !id.matches("[a-z0-9._-]+:[a-z0-9/._-]+"))
                    throw new IllegalArgumentException("Invalid highlight item");
                ids.add(id);
            }
            materials = List.copyOf(ids);
            if (focus != null && !ids.contains(focus)) throw new IllegalArgumentException("Invalid highlight focus");
        }
    }

    public SchematicInventoryBindingStore() {
        this(Collections.emptyMap(), null);
    }

    private SchematicInventoryBindingStore(Map<UUID, SchematicInventoryBinding> bindings, Highlight highlight) {
        this.bindings = Collections.unmodifiableMap(new LinkedHashMap<>(bindings));
        this.highlight = highlight;
    }

    public Highlight highlight() { return highlight; }

    public SchematicInventoryBindingStore withHighlight(Highlight value) {
        return Objects.equals(highlight, value) ? this : new SchematicInventoryBindingStore(bindings, value);
    }

    /**
     * Caller supplies the identity appropriate to the supported single-server scope.
     * 调用方按单服支持范围提供服务器及世界身份。
     */
    public static Path profilePath(Path configDirectory, String serverIdentity, String worldIdentity, UUID playerId) {
        return Objects.requireNonNull(configDirectory).resolve("dds-tweak")
                .resolve("schematic-inventory-bindings")
                .resolve(identityHash("server", serverIdentity))
                .resolve(identityHash("world", worldIdentity))
                .resolve(Objects.requireNonNull(playerId).toString() + ".json");
    }

    private static String identityHash(String kind, String value) {
        if (value == null || value.trim().isEmpty() || value.length() > 4096)
            throw new IllegalArgumentException("Missing or invalid binding profile identity");
        return UUID.nameUUIDFromBytes(("dds-tweak-binding:" + kind + ":" + value)
                .getBytes(StandardCharsets.UTF_8)).toString();
    }

    public SchematicInventoryBinding get(UUID placementId) {
        return bindings.getOrDefault(Objects.requireNonNull(placementId), DEFAULT);
    }

    /**
     * Prepare a copy; the caller publishes it only after save succeeds.
     * 先生成独立副本，落盘成功后调用方才能替换当前状态。
     */
    public SchematicInventoryBindingStore withBinding(UUID placementId, SchematicInventoryBinding binding) {
        return withBindings(Collections.singletonMap(placementId, binding));
    }

    /**
     * Apply a complete set of placement edits to one immutable snapshot.
     * 将一批投影修改应用到同一个不可变快照。
     */
    public SchematicInventoryBindingStore withBindings(Map<UUID, SchematicInventoryBinding> updates) {
        Objects.requireNonNull(updates);
        if (updates.isEmpty()) return this;

        Map<UUID, SchematicInventoryBinding> next = new LinkedHashMap<>(bindings);
        for (Map.Entry<UUID, SchematicInventoryBinding> entry : updates.entrySet()) {
            UUID placementId = Objects.requireNonNull(entry.getKey());
            SchematicInventoryBinding binding = Objects.requireNonNull(entry.getValue());
            if (binding.mode == SchematicInventoryBinding.Mode.AUTO) next.remove(placementId);
            else next.put(placementId, binding);
        }
        if (next.size() > MAX_BINDINGS)
            throw new IllegalArgumentException("Placement binding limit reached");
        return new SchematicInventoryBindingStore(next, highlight);
    }

    /**
     * Reconcile manual references against the complete catalog, including disabled areas.
     * 仅清理完整目录中不存在的手动关联；禁用区域保留，最后一项移除后显式不关联。
     */
    SchematicInventoryBindingStore withoutMissingAreas(Set<String> existingIds) {
        Objects.requireNonNull(existingIds);
        Map<UUID, SchematicInventoryBinding> updates = new LinkedHashMap<>();
        for (var entry : bindings.entrySet()) {
            SchematicInventoryBinding binding = entry.getValue();
            if (binding.mode != SchematicInventoryBinding.Mode.MANUAL) continue;
            List<String> remaining = binding.areaIds.stream().filter(existingIds::contains).toList();
            if (remaining.size() == binding.areaIds.size()) continue;
            updates.put(entry.getKey(), new SchematicInventoryBinding(
                    remaining.isEmpty() ? SchematicInventoryBinding.Mode.NONE : SchematicInventoryBinding.Mode.MANUAL,
                    remaining));
        }
        return withBindings(updates);
    }

    public static SchematicInventoryBindingStore load(Path path) throws IOException {
        if (!Files.exists(path)) return new SchematicInventoryBindingStore();
        long size = Files.size(path);
        if (size < 2 || size > MAX_BYTES) throw new IOException("Invalid placement binding file size");
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonObject root = new JsonParser().parse(reader).getAsJsonObject();
            JsonElement format = root.get("format");
            if (format == null || !format.isJsonPrimitive() || !format.getAsJsonPrimitive().isNumber()
                    || !Integer.toString(FORMAT).equals(format.getAsString()))
                throw new IllegalArgumentException("Unsupported placement binding format");
            JsonArray entries = root.getAsJsonArray("bindings");
            if (entries == null || entries.size() > MAX_BINDINGS)
                throw new IllegalArgumentException("Invalid placement bindings");
            Map<UUID, SchematicInventoryBinding> restored = new LinkedHashMap<>();
            for (JsonElement value : entries) {
                JsonObject entry = value.getAsJsonObject();
                String id = requiredString(entry.get("placement"));
                UUID placement = UUID.fromString(id);
                if (!placement.toString().equals(id) || restored.containsKey(placement))
                    throw new IllegalArgumentException("Invalid or duplicate placement identity");
                SchematicInventoryBinding.Mode mode = SchematicInventoryBinding.Mode.valueOf(
                        requiredString(entry.get("mode")));
                JsonArray areas = entry.getAsJsonArray("areas");
                if (areas == null || areas.size() > 32)
                    throw new IllegalArgumentException("Invalid binding area list");
                List<String> ids = new ArrayList<>();
                for (JsonElement area : areas) ids.add(requiredString(area));
                restored.put(placement, new SchematicInventoryBinding(mode, ids));
            }
            Highlight highlight = null;
            if (root.has("highlight")) {
                JsonObject entry = root.getAsJsonObject("highlight");
                UUID placement = UUID.fromString(requiredString(entry.get("placement")));
                JsonArray values = entry.getAsJsonArray("materials");
                if (values == null || values.size() > 8192) throw new IllegalArgumentException("Invalid highlight materials");
                List<String> materials = new ArrayList<>();
                for (JsonElement value : values) materials.add(requiredString(value));
                highlight = new Highlight(placement, materials, entry.has("focus") ? requiredString(entry.get("focus")) : null);
            }
            return new SchematicInventoryBindingStore(restored, highlight);
        } catch (RuntimeException error) {
            throw new IOException("Invalid placement binding file (original retained)", error);
        }
    }

    private static String requiredString(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
            throw new IllegalArgumentException("Invalid binding string");
        return value.getAsString();
    }

    public void save(Path path) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        JsonArray entries = new JsonArray();
        for (Map.Entry<UUID, SchematicInventoryBinding> binding : bindings.entrySet()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("placement", binding.getKey().toString());
            entry.addProperty("mode", binding.getValue().mode.name());
            JsonArray areas = new JsonArray();
            for (String area : binding.getValue().areaIds) areas.add(area);
            entry.add("areas", areas);
            entries.add(entry);
        }
        root.add("bindings", entries);
        if (highlight != null) {
            JsonObject entry = new JsonObject();
            entry.addProperty("placement", highlight.placement().toString());
            JsonArray materials = new JsonArray();
            for (String id : highlight.materials()) materials.add(id);
            entry.add("materials", materials);
            if (highlight.focus() != null) entry.addProperty("focus", highlight.focus());
            root.add("highlight", entry);
        }
        byte[] encoded = DdsTweakJsonFiles.prettyPrint(root).getBytes(StandardCharsets.UTF_8);
        if (encoded.length > MAX_BYTES)
            throw new IOException("Placement binding file exceeds limit");
        Path parent = path.toAbsolutePath().getParent();
        if (parent == null) throw new IOException("Missing binding file parent");
        Files.createDirectories(parent);
        Path temp = Files.createTempFile(parent, ".schematic-binding-", ".tmp");
        try {
            Files.write(temp, encoded);
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
