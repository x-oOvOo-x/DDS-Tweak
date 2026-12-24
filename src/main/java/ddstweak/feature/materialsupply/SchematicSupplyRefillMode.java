package ddstweak.feature.materialsupply;

import fi.dy.masa.malilib.config.IConfigOptionListEntry;
import fi.dy.masa.malilib.util.StringUtils;

/**
 * Chooses stock refill quantity independently of schematic placement scope.
 * 独立控制补货数量，不改变 SINGLE/GROUP 的投影范围语义。
 */
public enum SchematicSupplyRefillMode implements IConfigOptionListEntry {
    SINGLE("single"), STACK("stack"), SMART("smart");

    private final String key;

    SchematicSupplyRefillMode(String key) {
        this.key = key;
    }

    @Override
    public String getStringValue() {
        return key;
    }

    @Override
    public String getDisplayName() {
        return StringUtils.translate("dds-tweak.material_supply.refill_mode." + key);
    }

    @Override
    public IConfigOptionListEntry cycle(boolean forward) {
        SchematicSupplyRefillMode[] modes = values();
        return modes[(ordinal() + (forward ? 1 : modes.length - 1)) % modes.length];
    }

    @Override
    public IConfigOptionListEntry fromString(String value) {
        for (SchematicSupplyRefillMode mode : values()) {
            if (mode.key.equalsIgnoreCase(value)) return mode;
        }
        return SMART;
    }
}
