package ddstweak.mixin.integration.schematicinventory;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

//#if MC >= 12111
import ddstweak.integration.dds.schematicinventory.SchematicInventoryHighlights;
import ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialListClient;
import ddstweak.platform.minecraft.MinecraftCompat;
import fi.dy.masa.litematica.materials.MaterialListHudRenderer;
import fi.dy.masa.malilib.render.GuiContext;
import net.minecraft.client.Minecraft;
//#if MC >= 260100
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif
//#if MC >= 260400
//$$ import net.minecraft.client.gui.components.inventory.SlotWidget;
//#endif
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Unique;
import com.llamalad7.mixinextras.sugar.Local;

//#if MC >= 260400
//$$ @Mixin(SlotWidget.class)
//#else
@Mixin(AbstractContainerScreen.class)
//#endif
public abstract class ContainerScreenMaterialHighlightMixin {
    //#if MC >= 260400
    //$$ @Inject(method = "extractWidgetRenderState", at = @At("RETURN"))
    //$$ private void dds$renderWarehouseSlotHighlight(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
        //$$ SlotWidget widget = (SlotWidget) (Object) this;
        //$$ dds$drawHighlight(GuiContext.fromGuiGraphics(graphics), widget.slot(),
                //$$ widget.getX() + (widget.getWidth() - 16) / 2, widget.getY() + (widget.getHeight() - 16) / 2);
    //$$ }
    //#elseif MC >= 260100
    //$$ @Inject(method = "extractSlot", at = @At("RETURN"))
    //$$ private void dds$renderWarehouseSlotHighlight(GuiGraphicsExtractor graphics,
            //$$ Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        //$$ dds$drawHighlight(GuiContext.fromGuiGraphics(graphics), slot, slot.x, slot.y);
    //$$ }
    //#else
    @Inject(method = "renderSlot", at = @At("RETURN"))
    private void dds$renderWarehouseSlotHighlight(CallbackInfo ci, @Local(argsOnly = true) GuiGraphics graphics,
            @Local(argsOnly = true) Slot slot) {
        dds$drawHighlight(GuiContext.fromGuiGraphics(graphics), slot, slot.x, slot.y);
    }
    //#endif

    @Unique private static void dds$drawHighlight(GuiContext context, Slot slot, int x, int y) {
        Minecraft mc = Minecraft.getInstance();
        if (!(MinecraftCompat.screen(mc) instanceof AbstractContainerScreen<?>)
                || MinecraftCompat.screen(mc) instanceof CreativeModeInventoryScreen
                || !slot.isActive() || !slot.hasItem()) return;
        if (!SchematicInventoryMaterialListClient.shouldHighlightSlot(mc, slot.getItem())
                || SchematicInventoryHighlights.isBoundSlot(mc, slot)) return;
        var color = SchematicInventoryHighlights.highlightColor();
        MaterialListHudRenderer.renderOutlinedBox(context, x, y, 16, 16,
                color.withAlpha(.20F).intValue, color.withAlpha(.35F).intValue
                //#if MC < 260100
                , 1F
                //#endif
        );
    }
}
//#else
//$$ @Pseudo
//$$ @Mixin(targets = "net.minecraft.client.gui.screens.inventory.AbstractContainerScreen")
//$$ public abstract class ContainerScreenMaterialHighlightMixin {}
//#endif
