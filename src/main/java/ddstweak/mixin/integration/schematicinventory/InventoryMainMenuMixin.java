package ddstweak.mixin.integration.schematicinventory;

//#if MC >= 12111
import ddstweak.integration.dds.schematicinventory.SchematicInventoryBindingManagerScreen;
import ddstweak.integration.dds.schematicinventory.SchematicInventoryData;
import ddstweak.integration.dds.schematicinventory.SchematicInventoryMenuLayout;
import ddstweak.platform.minecraft.MinecraftCompat;
import fi.dy.masa.litematica.gui.GuiMainMenu;
import fi.dy.masa.malilib.gui.button.ButtonBase;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.gui.widgets.WidgetBase;
import fi.dy.masa.malilib.util.StringUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fi.dy.masa.malilib.gui.GuiBase", remap = false)
public abstract class InventoryMainMenuMixin {
    //#if MC >= 260400
    //$$ @Shadow @Final protected List<WidgetBase> widgets;
    //#else
    @Shadow @Final private List<ButtonBase> buttons;
    @Shadow @Final private List<WidgetBase> widgets;
    //#endif
    @Unique private ButtonGeneric dds$inventoryButton;

    // Layout after all initGui hooks have added their buttons, including other mods.
    // 绘制前按实际按钮占位布局，兼容其他模组在初始化时追加的按钮。
//#if MC >= 260400
    //$$ @Inject(method = "drawWidgets", at = @At("HEAD"), remap = false)
//#else
    @Inject(method = "drawButtons", at = @At("HEAD"), remap = false)
//#endif
    private void dds$layoutInventoryButton(CallbackInfo ci) {
        if (!((Object) this instanceof GuiMainMenu menu)) return;
//#if MC >= 260400
        //$$ List<? extends WidgetBase> buttonList = widgets;
//#else
        List<? extends WidgetBase> buttonList = buttons;
//#endif
        if (!SchematicInventoryData.enabled()) {
            buttonList.remove(dds$inventoryButton);
            dds$inventoryButton = null;
            return;
        }
        String label = StringUtils.translate("dds-tweak.schematic_inventory.bind");
        List<SchematicInventoryMenuLayout.Rect> occupied = new ArrayList<>();
        //#if MC < 260400
        for (ButtonBase button : buttons) {
            if (button != dds$inventoryButton) occupied.add(dds$rect(button));
        }
        //#endif
        for (WidgetBase widget : widgets) {
            if (widget != dds$inventoryButton) occupied.add(dds$rect(widget));
        }
        SchematicInventoryMenuLayout.Rect slot = SchematicInventoryMenuLayout.find(
                menu.getScreenWidth(), menu.getScreenHeight(), menu.getStringWidth(label) + 12, occupied);
        if (slot == null) {
            buttonList.remove(dds$inventoryButton);
            dds$inventoryButton = null;
            return;
        }
        if (dds$inventoryButton == null || !buttonList.contains(dds$inventoryButton)) {
            dds$inventoryButton = menu.addButton(
                    new ButtonGeneric(slot.x(), slot.y(), slot.width(), slot.height(), label),
                    (button, mouseButton) -> {
                        MinecraftCompat.setScreen(Minecraft.getInstance(), new SchematicInventoryBindingManagerScreen(menu));
                        //#if MC >= 260400
                        //$$ return true;
                        //#endif
                    });
        } else {
            dds$inventoryButton.setPosition(slot.x(), slot.y());
            dds$inventoryButton.setWidth(slot.width());
            dds$inventoryButton.setDisplayString(label);
        }
    }

    @Unique private static SchematicInventoryMenuLayout.Rect dds$rect(WidgetBase widget) {
        return new SchematicInventoryMenuLayout.Rect(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
    }
}
//#else
//$$ @org.spongepowered.asm.mixin.Pseudo
//$$ @org.spongepowered.asm.mixin.Mixin(targets = "fi.dy.masa.malilib.gui.GuiBase", remap = false)
//$$ public abstract class InventoryMainMenuMixin {}
//#endif
