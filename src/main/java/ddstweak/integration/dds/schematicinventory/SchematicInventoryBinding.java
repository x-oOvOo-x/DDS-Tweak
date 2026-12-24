package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialArea;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Resolves inventory sources without editing the shared material-area catalog.
 * 解析投影库存来源，不改变共享材料选区或 SMS 取材范围。
 */
public final class SchematicInventoryBinding {
    public enum Mode { AUTO, MANUAL, NONE }
    public enum Status { READY, UNBOUND, AMBIGUOUS, DISABLED, INVALID }

    public final Mode mode;
    public final List<String> areaIds;

    public SchematicInventoryBinding(Mode mode, List<String> areaIds) {
        this.mode = Objects.requireNonNull(mode);
        Objects.requireNonNull(areaIds);
        if (mode == Mode.MANUAL ? areaIds.isEmpty() : !areaIds.isEmpty())
            throw new IllegalArgumentException("Invalid binding mode or area list");
        if (areaIds.size() > 32 || new HashSet<>(areaIds).size() != areaIds.size())
            throw new IllegalArgumentException("Invalid area count or duplicate IDs");
        for (String id : areaIds) {
            if (id == null || !UUID.fromString(id).toString().equals(id))
                throw new IllegalArgumentException("Invalid area ID");
        }
        this.areaIds = Collections.unmodifiableList(new ArrayList<>(areaIds));
    }

    public static final class Resolution {
        public final Status status;
        public final List<MaterialArea> areas;

        private Resolution(Status status, List<MaterialArea> areas) {
            this.status = status;
            this.areas = Collections.unmodifiableList(new ArrayList<>(areas));
        }
    }

    public Resolution resolve(String placementName, List<MaterialArea> catalog) {
        Objects.requireNonNull(catalog);
        if (mode == Mode.NONE) return empty(Status.UNBOUND);

        List<MaterialArea> matches = new ArrayList<>();
        if (mode == Mode.AUTO) {
            if (placementName == null || placementName.isEmpty()) return empty(Status.UNBOUND);
            for (MaterialArea area : catalog) {
                if (placementName.equals(area.name)) matches.add(area);
            }
            if (matches.isEmpty()) return empty(Status.UNBOUND);
            if (matches.size() > 1) return empty(Status.AMBIGUOUS);
        } else {
            Set<String> remaining = new HashSet<>(areaIds);
            for (MaterialArea area : catalog) {
                if (remaining.remove(area.id)) matches.add(area);
            }
            if (!remaining.isEmpty()) return empty(Status.INVALID);
        }

        // Never silently substitute another area when a binding is unavailable.
        // 绑定不可用时不静默替换为其他选区。
        for (MaterialArea area : matches) {
            if (!area.enabled) return empty(Status.DISABLED);
        }
        return new Resolution(Status.READY, matches);
    }

    private static Resolution empty(Status status) {
        return new Resolution(status, Collections.emptyList());
    }
}
