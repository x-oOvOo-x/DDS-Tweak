package ddstweak.mixin.integration.schematicinventory;

//#if MC >= 12111
import ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialListClient;
import fi.dy.masa.litematica.gui.GuiMaterialList;
import fi.dy.masa.litematica.gui.widgets.WidgetListMaterialList;
import fi.dy.masa.litematica.gui.widgets.WidgetMaterialListEntry;
import fi.dy.masa.litematica.materials.MaterialListBase;
import fi.dy.masa.litematica.materials.MaterialListEntry;
import fi.dy.masa.malilib.gui.GuiListBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "fi.dy.masa.litematica.gui.GuiMaterialList", remap = false)
public abstract class GuiMaterialListMixin extends GuiListBase<MaterialListEntry, WidgetMaterialListEntry, WidgetListMaterialList>
        implements SchematicInventoryMaterialListClient.Refresh {
    protected GuiMaterialListMixin() { super(10, 44); }

    @Override public void dds$refreshInventoryRows() {
        MaterialListBase list = ((GuiMaterialList) (Object) this).getMaterialList();
        WidgetMaterialListEntry.setMaxNameLength(list.getMaterialsAll(), list.getMultiplier());
        if (getListWidget() != null) getListWidget().refreshEntries();
    }
}
//#else
//$$ @org.spongepowered.asm.mixin.Pseudo
//$$ @org.spongepowered.asm.mixin.Mixin(targets = "fi.dy.masa.litematica.gui.GuiMaterialList", remap = false)
//$$ public abstract class GuiMaterialListMixin {}
//#endif
