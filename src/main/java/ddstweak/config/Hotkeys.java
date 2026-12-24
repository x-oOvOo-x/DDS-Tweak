package ddstweak.config;

import com.google.common.collect.ImmutableList;
import ddstweak.platform.malilib.MalilibCompat;
import fi.dy.masa.malilib.config.options.ConfigHotkey;
import java.util.List;

/**
 * Declares shared client hotkeys and their defaults.
 * 集中定义客户端快捷键及默认按键。
 */
public final class Hotkeys {
    private static final String KEY="dds-tweak.config.hotkey";
    public static final ConfigHotkey OPEN_CONFIG_SCREEN=MalilibCompat.hotkey("openConfigScreen","LEFT_ALT,V",KEY);
    public static final ConfigHotkey OPEN_CARPET_RULE_MANAGER=MalilibCompat.hotkey("openCarpetRuleManager","F7",KEY);
    //#if MC >= 11601
    public static final ConfigHotkey CAMERA_PLAYER_SELECTOR=MalilibCompat.hotkey("cameraPlayerSelector","R",KEY);
    //#endif
    public static final ConfigHotkey CLICK_THROUGH_FOREGROUND=MalilibCompat.modifierHotkey("clickThroughForeground","LEFT_CONTROL",KEY);
    public static final ConfigHotkey EDIT_CREATIVE_CLEAR_SLOTS=MalilibCompat.guiHotkey("editCreativeClearSlots","LEFT_ALT,L",KEY);
    public static final ConfigHotkey DDS_UNDO=MalilibCompat.hotkey("ddsUndo","LEFT_CONTROL,Z",KEY);
    public static final ConfigHotkey DDS_REDO=MalilibCompat.hotkey("ddsRedo","LEFT_CONTROL,LEFT_ALT,Z",KEY);
    //#if MC >= 12111
    public static final ConfigHotkey FAKE_PLAYER_DISTANCE=MalilibCompat.hotkey("fakePlayerDistance","",KEY);
    public static final ConfigHotkey FAKE_PLAYER_RANGE_PREVIEW=new ConfigHotkey("fakePlayerRangePreview","",
            fi.dy.masa.malilib.hotkeys.KeybindSettings.PRESS_ALLOWEXTRA).apply(KEY);
    public static final ConfigHotkey MATERIAL_SELECTION_MODE=MalilibCompat.hotkey("materialSupplySelectionMode","",KEY);
    public static final ConfigHotkey INSPECT_REDSTONE_TARGET=MalilibCompat.hotkey("inspectRedstoneTarget","",KEY);
    public static final ConfigHotkey RESCAN_REDSTONE=MalilibCompat.hotkey("rescanRedstone","",KEY);
    public static final ConfigHotkey OPEN_MATERIAL_MANAGER=MalilibCompat.hotkey("openMaterialSupplyManager","",KEY);
    public static final ConfigHotkey MATERIAL_ADD_CONTAINER=MalilibCompat.hotkey("materialSupplyAddContainer","",KEY);
    //#endif
    //#if MC >= 12111
    public static final ConfigHotkey SCHEMATIC_INVENTORY_FOCUS=MalilibCompat.hotkey("schematicInventoryFocus","LEFT_ALT,F",KEY);
    public static final ConfigHotkey SCHEMATIC_INVENTORY_REFRESH=MalilibCompat.hotkey("schematicInventoryRefresh","LEFT_ALT,H",KEY);
    //#endif
    public static final List<ConfigHotkey> HOTKEY_LIST=ImmutableList.of(OPEN_CONFIG_SCREEN,OPEN_CARPET_RULE_MANAGER,
            //#if MC >= 11601
            CAMERA_PLAYER_SELECTOR,
            //#endif
            CLICK_THROUGH_FOREGROUND,DDS_UNDO,DDS_REDO,EDIT_CREATIVE_CLEAR_SLOTS
            //#if MC >= 12111
            ,OPEN_MATERIAL_MANAGER,MATERIAL_ADD_CONTAINER,MATERIAL_SELECTION_MODE,FAKE_PLAYER_DISTANCE,FAKE_PLAYER_RANGE_PREVIEW,INSPECT_REDSTONE_TARGET,RESCAN_REDSTONE
            //#endif
            //#if MC >= 12111
            ,SCHEMATIC_INVENTORY_FOCUS,SCHEMATIC_INVENTORY_REFRESH
            //#endif
    );
    private Hotkeys(){}
}
