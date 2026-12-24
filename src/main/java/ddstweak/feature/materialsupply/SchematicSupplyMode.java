package ddstweak.feature.materialsupply;

import fi.dy.masa.malilib.config.IConfigOptionListEntry;
import fi.dy.masa.malilib.util.StringUtils;

/** Client preference only; the server must verify every material request. */
public enum SchematicSupplyMode implements IConfigOptionListEntry {
    SINGLE("single"), GROUP("group");
    private final String value;
    SchematicSupplyMode(String value){this.value=value;}
    @Override public String getStringValue(){return value;}
    @Override public String getDisplayName(){return StringUtils.translate("dds-tweak.material_supply.mode."+value);}
    @Override public IConfigOptionListEntry cycle(boolean forward){
        SchematicSupplyMode[] values=values();
        return values[(ordinal()+(forward?1:values.length-1))%values.length];
    }
    @Override public IConfigOptionListEntry fromString(String value){
        for(SchematicSupplyMode mode:values())if(mode.value.equalsIgnoreCase(value))return mode;
        return SINGLE;
    }
}
