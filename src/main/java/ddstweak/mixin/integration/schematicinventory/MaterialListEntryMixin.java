package ddstweak.mixin.integration.schematicinventory;

//#if MC >= 12111
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialListClient;
import fi.dy.masa.litematica.materials.MaterialListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "fi.dy.masa.litematica.materials.MaterialListEntry", remap = false)
public abstract class MaterialListEntryMixin implements SchematicInventoryMaterialListClient.NativeAvailability {
    @Shadow private int countAvailable;
    @Override public int dds$getNativeAvailable() { return countAvailable; }
    @ModifyReturnValue(method = "getCountAvailable", at = @At("RETURN"), remap = false)
    private int dds$warehouseAvailability(int current) {
        MaterialListEntry entry = (MaterialListEntry) (Object) this;
        int available = SchematicInventoryMaterialListClient.available(entry, current);
        SchematicInventoryMaterialListClient.trackHudEntry(entry);
        return available;
    }
}
//#else
//$$ @org.spongepowered.asm.mixin.Pseudo
//$$ @org.spongepowered.asm.mixin.Mixin(targets = "fi.dy.masa.litematica.materials.MaterialListEntry", remap = false)
//$$ public abstract class MaterialListEntryMixin {}
//#endif
