package ddstweak.mixin.integration.schematicinventory;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Slot.class)
public interface SlotContainerAccessor {
    @Accessor("container") Container dds$getContainer();
}
