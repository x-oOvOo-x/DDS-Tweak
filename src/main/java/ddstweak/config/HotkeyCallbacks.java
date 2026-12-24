package ddstweak.config;

import ddstweak.gui.DDSTweakConfigScreen;
import ddstweak.feature.carpetrules.CarpetRuleManagerScreen;
import ddstweak.feature.quickmute.QuickMute;
//#if MC >= 12111
import ddstweak.feature.materialsupply.MaterialSupplyClientAreas;
import ddstweak.feature.redstoneinspector.RedstoneInspectorFeature;
import ddstweak.integration.dds.fakeplayerdistance.FakePlayerDistanceClient;
//#endif
import ddstweak.platform.minecraft.MinecraftCompat;
import ddstweak.integration.dds.undoredo.DdsUndoRedoClientNetwork;
import ddstweak.integration.dds.undoredo.DdsUndoRedoPackets;
import ddstweak.network.DdsClientNetwork;
import ddstweak.network.ownership.DdsLocalOwnershipResolver;
import ddstweak.network.ownership.DdsLocalOwnershipDecision;
import net.minecraft.client.Minecraft;

/**
 * Binds registered hotkeys to their client actions.
 * 将已注册快捷键关联到客户端操作。
 */
public final class HotkeyCallbacks {
    private HotkeyCallbacks(){}

    public static void init(){
        Hotkeys.OPEN_CONFIG_SCREEN.getKeybind().setCallback((action,key)->{
            MinecraftCompat.setScreen(Minecraft.getInstance(),new DDSTweakConfigScreen());
            return true;
        });
        Hotkeys.OPEN_CARPET_RULE_MANAGER.getKeybind().setCallback((action,key)->{
            Minecraft mc=Minecraft.getInstance();
            if(mc==null||mc.player==null||mc.getConnection()==null
                    ||MinecraftCompat.screen(mc)!=null)return false;
            MinecraftCompat.setScreen(mc,new CarpetRuleManagerScreen(null));
            return true;
        });
        Hotkeys.EDIT_CREATIVE_CLEAR_SLOTS.getKeybind().setCallback((action,key)->ddstweak.feature.creativeclear.CreativeClearProtection.toggleEditing());
        Hotkeys.DDS_UNDO.getKeybind().setCallback((action,key)->sendUndoRedo(true));
        Hotkeys.DDS_REDO.getKeybind().setCallback((action,key)->sendUndoRedo(false));
        //#if MC >= 12111
        Hotkeys.MATERIAL_SELECTION_MODE.getKeybind().setCallback((action,key)->MaterialSupplyClientAreas.toggleSelection());
        Hotkeys.FAKE_PLAYER_DISTANCE.getKeybind().setCallback((action,key)->FakePlayerDistanceClient.openTarget());
        Hotkeys.FAKE_PLAYER_RANGE_PREVIEW.getKeybind().setCallback((action,key)->FakePlayerDistanceClient.togglePreview());
        Hotkeys.INSPECT_REDSTONE_TARGET.getKeybind().setCallback((action,key)->RedstoneInspectorFeature.inspectTarget());
        Hotkeys.RESCAN_REDSTONE.getKeybind().setCallback((action,key)->RedstoneInspectorFeature.requestRescan());
        Hotkeys.OPEN_MATERIAL_MANAGER.getKeybind().setCallback((action,key)->{
            Minecraft mc=Minecraft.getInstance();
            if(mc==null||mc.player==null||mc.getConnection()==null
                    ||MinecraftCompat.screen(mc)!=null)return false;
            MinecraftCompat.setScreen(mc,new ddstweak.feature.materialsupply.MaterialSupplyManagerScreen(null));
            return true;
        });
        Hotkeys.MATERIAL_ADD_CONTAINER.getKeybind().setCallback((action,key)->MaterialSupplyClientAreas.addContainerHotkey());
        //#endif
        //#if MC >= 12111
        Hotkeys.SCHEMATIC_INVENTORY_FOCUS.getKeybind().setCallback((action,key)->{
            if (!ddstweak.feature.litematicareplace.runtime.LitematicaReplaceAvailability.isSupported()) return false;
            return ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialListClient.focusFromWorld();
        });
        Hotkeys.SCHEMATIC_INVENTORY_REFRESH.getKeybind().setCallback((action,key)->{
            if (!ddstweak.feature.litematicareplace.runtime.LitematicaReplaceAvailability.isSupported()) return false;
            return ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialListClient.refreshFromWorld();
        });
        //#endif
        QuickMute.initialize();
    }

    private static boolean sendUndoRedo(boolean undo){
        // Identical user-configured shortcuts cannot issue two opposing requests.
        if(Hotkeys.DDS_UNDO.getStringValue().equals(Hotkeys.DDS_REDO.getStringValue()))return false;
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||mc.player==null||!mc.player.isCreative()
                ||mc.getConnection()==null||MinecraftCompat.screen(mc)!=null)return false;
        DdsLocalOwnershipDecision ownership=DdsLocalOwnershipResolver.current();
        boolean undoReady=DdsClientNetwork.canTakeOverInput(DdsUndoRedoPackets.UNDO_C2S);
        boolean redoReady=DdsClientNetwork.canTakeOverInput(DdsUndoRedoPackets.REDO_C2S);
        if(!ownership.tweakOwnsFeatureClient()||!undoReady||!redoReady)return false;
        return undo?DdsUndoRedoClientNetwork.sendUndo():DdsUndoRedoClientNetwork.sendRedo();
    }
}
