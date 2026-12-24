package ddstweak.feature.materialsupply;

import fi.dy.masa.malilib.config.IConfigOptionListEntry;
import fi.dy.masa.malilib.util.StringUtils;

/** A filter is a local preference and never a source of server authority. */
public enum SchematicSupplyFilterMode implements IConfigOptionListEntry {
    ALL("all"),WHITELIST("whitelist"),BLACKLIST("blacklist");
    private final String value;
    SchematicSupplyFilterMode(String value){this.value=value;}
    @Override public String getStringValue(){return value;}
    @Override public String getDisplayName(){return StringUtils.translate("dds-tweak.material_supply.filter."+value);}
    @Override public IConfigOptionListEntry cycle(boolean forward){
        SchematicSupplyFilterMode[] values=values();
        return values[(ordinal()+(forward?1:values.length-1))%values.length];
    }
    @Override public IConfigOptionListEntry fromString(String value){
        for(SchematicSupplyFilterMode mode:values())if(mode.value.equalsIgnoreCase(value))return mode;
        return ALL;
    }
}
