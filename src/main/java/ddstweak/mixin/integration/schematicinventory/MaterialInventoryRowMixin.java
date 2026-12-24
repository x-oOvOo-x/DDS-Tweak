package ddstweak.mixin.integration.schematicinventory;

//#if MC >= 12111
import ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialListClient;
import fi.dy.masa.litematica.materials.MaterialListEntry;
import fi.dy.masa.malilib.util.StringUtils;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.input.MouseButtonEvent;
//#if MC >= 260300
//$$ import org.lwjgl.sdl.SDLMouse;
//#else

//#endif

@Pseudo
@Mixin(targets = "fi.dy.masa.litematica.gui.widgets.WidgetMaterialListEntry", remap = false)
public abstract class MaterialInventoryRowMixin {
    @Shadow @Final private MaterialListEntry entry;
    @Shadow private static int maxCountLength3;

    // Only the available cell changes; native missing colors and filtering use confirmed data.
    // 仅修改已有数量单元格，缺失颜色和隐藏逻辑仍按确认数据计算。
    @ModifyArg(method = "render", at = @At(value = "INVOKE",
            target = "Lfi/dy/masa/litematica/gui/widgets/WidgetMaterialListEntry;drawString(Lfi/dy/masa/malilib/render/GuiContext;IIILjava/lang/String;)V",
            ordinal = 7), index = 4, remap = false)
    private String dds$displayWarehouseStatus(String original) {
        return SchematicInventoryMaterialListClient.displayAvailable(entry, original);
    }

    @Inject(method = "onMouseClickedImpl", at = @At("RETURN"), cancellable = true, remap = false)
    private void dds$selectWarehouseTarget(MouseButtonEvent click, boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir) {
//#if MC >= 260300
        //$$ boolean leftClick = click.button() == SDLMouse.SDL_BUTTON_LEFT;
//#else
        boolean leftClick = click.button() == 0;
//#endif
        if (!cir.getReturnValue() && entry != null && leftClick
                && SchematicInventoryMaterialListClient.selectTarget(entry)) cir.setReturnValue(true);
    }

    @Inject(method = "setMaxNameLength", at = @At("RETURN"), remap = false)
    private static void dds$fitWarehouseStatus(List<MaterialListEntry> materials, int multiplier, CallbackInfo ci) {
        for (MaterialListEntry entry : materials) {
            String text = SchematicInventoryMaterialListClient.displayAvailable(entry,
                    String.valueOf(entry.getCountAvailable()));
            maxCountLength3 = Math.max(maxCountLength3, StringUtils.getStringWidth(text));
        }
    }
}
//#else
//$$ @org.spongepowered.asm.mixin.Pseudo
//$$ @org.spongepowered.asm.mixin.Mixin(targets = "fi.dy.masa.litematica.gui.widgets.WidgetMaterialListEntry", remap = false)
//$$ public abstract class MaterialInventoryRowMixin {}
//#endif
