package ddstweak.gui.itempicker;

/**
 * Candidate scope for the shared client-side item and block registry picker.
 * 定义通用物品与方块注册表选择器的候选范围。
 */
public enum ItemPickerKind {
    ITEM, FOOD, BLOCK
    //#if MC >= 12111
    , SOUND, BLOCK_REGISTRY
    //#endif
}
