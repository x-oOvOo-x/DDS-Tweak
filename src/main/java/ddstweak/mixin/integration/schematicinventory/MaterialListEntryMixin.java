package ddstweak.mixin.integration.schematicinventory;

//#if MC >= 12111
import ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialListClient;
import fi.dy.masa.litematica.materials.MaterialListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "fi.dy.masa.litematica.materials.MaterialListEntry", remap = false)
public abstract class MaterialListEntryMixin implements SchematicInventoryMaterialListClient.NativeAvailability {
    @Shadow private int countAvailable;
    @Override public int dds$getNativeAvailable() { return countAvailable; }
    @Inject(method = "getCountAvailable", at = @At("RETURN"), cancellable = true, remap = false)
    private void dds$warehouseAvailability(CallbackInfoReturnable<Integer> cir) {
        MaterialListEntry entry = (MaterialListEntry) (Object) this;
        cir.setReturnValue(SchematicInventoryMaterialListClient.available(entry, cir.getReturnValue()));
        SchematicInventoryMaterialListClient.trackHudEntry(entry);
    }
}
//#else
//$$ @org.spongepowered.asm.mixin.Pseudo
//$$ @org.spongepowered.asm.mixin.Mixin(targets = "fi.dy.masa.litematica.materials.MaterialListEntry", remap = false)
//$$ public abstract class MaterialListEntryMixin {}
//#endif
