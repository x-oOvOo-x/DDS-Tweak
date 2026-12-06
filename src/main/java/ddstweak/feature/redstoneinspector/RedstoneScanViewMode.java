package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import fi.dy.masa.malilib.config.IConfigOptionListEntry;
import fi.dy.masa.malilib.util.StringUtils;

import java.util.Set;

/** Single-role discovery filter for the first in-game inspection UI. */
public enum RedstoneScanViewMode implements IConfigOptionListEntry {
    ALL("all", Set.of()),
    SOURCES("sources", Set.of(RedstoneRole.SIGNAL_SOURCE)),
    RECEIVERS("receivers", Set.of(RedstoneRole.SIGNAL_RECEIVER)),
    ACTUATORS("actuators", Set.of(RedstoneRole.ACTUATOR));

    private final String id;
    private final Set<RedstoneRole> roles;

    RedstoneScanViewMode(String id, Set<RedstoneRole> roles) {
        this.id = id;
        this.roles = roles;
    }

    public Set<RedstoneRole> roles() {
        return roles;
    }

    @Override public String getStringValue() { return id; }

    @Override public String getDisplayName() {
        return StringUtils.translate("dds-tweak.redstone_inspector.mode." + id);
    }

    @Override public IConfigOptionListEntry cycle(boolean forward) {
        RedstoneScanViewMode[] values = values();
        return values[(ordinal() + (forward ? 1 : values.length - 1)) % values.length];
    }

    @Override public IConfigOptionListEntry fromString(String value) {
        for (RedstoneScanViewMode mode : values()) {
            if (mode.id.equalsIgnoreCase(value)) return mode;
        }
        return ALL;
    }
}
//#endif
