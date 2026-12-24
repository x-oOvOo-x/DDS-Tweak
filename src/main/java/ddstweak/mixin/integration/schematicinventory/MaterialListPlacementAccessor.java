package ddstweak.mixin.integration.schematicinventory;

//#if MC >= 12111
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "fi.dy.masa.litematica.materials.MaterialListPlacement", remap = false)
public interface MaterialListPlacementAccessor {
    @Accessor("placement")
    SchematicPlacement dds$getPlacement();
}
//#else
//$$ @org.spongepowered.asm.mixin.Pseudo
//$$ @org.spongepowered.asm.mixin.Mixin(targets = "fi.dy.masa.litematica.materials.MaterialListPlacement", remap = false)
//$$ public interface MaterialListPlacementAccessor {}
//#endif
