package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import java.util.Objects;
import java.util.Set;

/**
 * Immutable discovery filter. An empty role or include set means "any".
 * Exclusions always win; all block IDs are exact, namespaced registry IDs.
 */
public record RedstoneScanFilter(Set<RedstoneRole> roles, Set<String> includeIds, Set<String> excludeIds) {
    public RedstoneScanFilter {
        roles = Set.copyOf(Objects.requireNonNull(roles, "roles"));
        includeIds = Set.copyOf(Objects.requireNonNull(includeIds, "includeIds"));
        excludeIds = Set.copyOf(Objects.requireNonNull(excludeIds, "excludeIds"));
        if (includeIds.stream().anyMatch(id -> id == null || !id.contains(":"))
                || excludeIds.stream().anyMatch(id -> id == null || !id.contains(":"))) {
            throw new IllegalArgumentException("Block filters require namespaced registry IDs");
        }
    }

    public static RedstoneScanFilter all() {
        return new RedstoneScanFilter(Set.of(), Set.of(), Set.of());
    }

    /** Roles are matched with OR semantics. An empty catalog classification never passes. */
    public boolean matches(String blockId, Set<RedstoneRole> blockRoles) {
        if (blockId == null || blockRoles == null || blockRoles.isEmpty()) return false;
        if (matchesConfiguredBlock(excludeIds, blockId)) return false;
        if (!includeIds.isEmpty() && !matchesConfiguredBlock(includeIds, blockId)) return false;
        return roles.isEmpty() || !java.util.Collections.disjoint(roles, blockRoles);
    }

    /**
     * Selecting the redstone torch item also covers its wall-mounted block state.
     * The wall variant has no separate item form and is registered as a distinct block ID.
     * Selecting the itemless wall variant remains specific to that variant.
     */
    private static boolean matchesConfiguredBlock(Set<String> configuredIds, String blockId) {
        return configuredIds.contains(blockId)
                || ("minecraft:redstone_wall_torch".equals(blockId)
                    && configuredIds.contains("minecraft:redstone_torch"));
    }
}
//#endif
