package ddstweak.mixin.fakeplayer;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
//#if MC >= 260400
//$$ import net.minecraft.client.gui.components.inventory.SlotWidget;
//$$ import org.spongepowered.asm.mixin.gen.Invoker;
//#endif

/**
 * Exposes the hovered slot for validated fake-player actions.
 * 向已验证的假人操作提供鼠标悬停槽位。
 */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor{
    //#if MC >= 260400
    //$$ @Invoker("getHoveredSlot") SlotWidget ddsTweak$invokeHoveredSlot();
    //#else
    @Accessor("hoveredSlot") Slot ddsTweak$getHoveredSlot();
    //#endif
    @Accessor("leftPos") int ddstweak$clearLeftPos();
    @Accessor("topPos") int ddstweak$clearTopPos();
    @Accessor("imageWidth") int ddstweak$clearImageWidth();
    @Accessor("imageHeight") int ddstweak$clearImageHeight();
}
