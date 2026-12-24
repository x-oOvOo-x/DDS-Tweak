package ddstweak.mixin.integration.schematicinventory;

//#if MC >= 12111
import ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialListClient;
import fi.dy.masa.litematica.materials.MaterialListBase;
import fi.dy.masa.litematica.materials.MaterialListEntry;
import java.util.Set;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fi.dy.masa.litematica.materials.MaterialListBase", remap = false)
public abstract class MaterialListBaseMixin implements SchematicInventoryMaterialListClient.MaterialListReady {
    @Shadow @Final protected Set<MaterialListEntry> ignored;
    @org.spongepowered.asm.mixin.Unique private boolean dds$ready;

    @Override public boolean dds$isIgnored(MaterialListEntry entry) { return ignored.contains(entry); }

    @Inject(method = "setMaterialListEntries", at = @At("RETURN"), remap = false)
    private void dds$materialListCompleted(CallbackInfo ci) { dds$ready = true; }

    @Override public boolean dds$materialListReady() { return dds$ready; }

    @Inject(method = "recreateFilteredList", at = @At("HEAD"), remap = false)
    private void dds$restoreExpiredWarehouseRows(CallbackInfo ci) {
        MaterialListBase list = (MaterialListBase) (Object) this;
        if (list.getHideAvailable() && SchematicInventoryMaterialListClient.extendsList(list))
            list.refreshPreFilteredList();
    }
}
//#else
//$$ @org.spongepowered.asm.mixin.Pseudo
//$$ @org.spongepowered.asm.mixin.Mixin(targets = "fi.dy.masa.litematica.materials.MaterialListBase", remap = false)
//$$ public abstract class MaterialListBaseMixin {}
//#endif
