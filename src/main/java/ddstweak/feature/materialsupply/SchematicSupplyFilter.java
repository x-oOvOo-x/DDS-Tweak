package ddstweak.feature.materialsupply;

import ddstweak.feature.shulkerrestock.RestockPreferencePolicy;
import java.util.List;

/**
 * SMS item-ID filters are independent of automatic restocking preferences.
 * SMS 的物品名单与自动补货完全隔离，基础安全排除不能被白名单绕过。
 */
public final class SchematicSupplyFilter {
    private SchematicSupplyFilter(){}
    public static boolean allows(String itemId,boolean tool,int maxStackSize,boolean allowTools,
                                 boolean allowNonStackable,SchematicSupplyFilterMode mode,List<String> ids){
        if(itemId==null||mode==null||ids==null||!RestockPreferencePolicy.valid(ids)
                ||!itemId.matches("[a-z0-9._-]+:[a-z0-9/._-]+"))return false;
        if(tool&&!allowTools||maxStackSize<=1&&!allowNonStackable||maxStackSize<=0||maxStackSize>64)return false;
        if(mode==SchematicSupplyFilterMode.ALL)return true;
        boolean listed=ids.contains(itemId);
        return mode==SchematicSupplyFilterMode.WHITELIST?listed:!listed;
    }
}
