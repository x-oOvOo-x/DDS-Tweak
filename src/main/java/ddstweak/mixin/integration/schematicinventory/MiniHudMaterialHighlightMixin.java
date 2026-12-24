package ddstweak.mixin.integration.schematicinventory;

//#if MC >= 12111
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import ddstweak.integration.dds.schematicinventory.SchematicInventoryHighlights;
import ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialListClient;
import fi.dy.masa.litematica.materials.MaterialListHudRenderer;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.malilib.render.InventoryOverlayContext;
import fi.dy.masa.malilib.render.InventoryOverlayType;
import net.minecraft.world.Container;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import java.util.Set;

@Pseudo
@Mixin(targets = "fi.dy.masa.malilib.render.InventoryOverlayScreen", remap = false)
public abstract class MiniHudMaterialHighlightMixin {
    @Shadow String modId;
    @Shadow private InventoryOverlayContext previewData;

    // Overlay the same coordinates used by the original preview, after item extraction.
    // 复用原生预览坐标，在物品图标提取之后覆盖高亮。
    //#if MC >= 260400
    //$$ @WrapOperation(method = "renderData", at = @At(value = "INVOKE",
            //$$ target = "Lfi/dy/masa/malilib/render/InventoryOverlay;renderInventoryStacks(Lfi/dy/masa/malilib/render/GuiContext;Lfi/dy/masa/malilib/render/InventoryOverlayType;Lnet/minecraft/world/Container;IIIIILjava/util/Set;)V"),
            //$$ remap = false, require = 1)
    //$$ private void dds$highlightPreviewStacks(GuiContext ctx, InventoryOverlayType type, Container inv,
            //$$ int x, int y, int columns, int start, int max, Set<Integer> disabled, Operation<Void> original) {
        //$$ original.call(ctx, type, inv, x, y, columns, start, max, disabled);
    //#elseif MC >= 260100
    //$$ @WrapOperation(method = "renderData", at = @At(value = "INVOKE",
            //$$ target = "Lfi/dy/masa/malilib/render/InventoryOverlay;renderInventoryStacks(Lfi/dy/masa/malilib/render/GuiContext;Lfi/dy/masa/malilib/render/InventoryOverlayType;Lnet/minecraft/world/Container;IIIIILjava/util/Set;DD)V"),
            //$$ remap = false, require = 0)
    //$$ private void dds$highlightPreviewStacks(GuiContext ctx, InventoryOverlayType type, Container inv,
            //$$ int x, int y, int columns, int start, int max, Set<Integer> disabled,
            //$$ double mouseX, double mouseY, Operation<Void> original) {
        //$$ original.call(ctx, type, inv, x, y, columns, start, max, disabled, mouseX, mouseY);
    //#else
    @org.spongepowered.asm.mixin.injection.Inject(method = "renderData", at = @At("RETURN"), remap = false)
    private void dds$highlightPreviewStacks(GuiContext ctx, int mouseX, int mouseY, float delta,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (!"minihud".equals(modId) || ctx.mc().level == null || previewData == null
                || previewData.inv() == null || previewData.entity() != null
                || !SchematicInventoryHighlights.isLocationContainer(previewData.be())) return;
        Container inv = previewData.inv();
        int start = 0, max = inv.getContainerSize();
        InventoryOverlayType type = fi.dy.masa.malilib.render.InventoryOverlay.getBestInventoryType(
                previewData, inv, previewData.data() != null ? previewData.data() : new fi.dy.masa.malilib.util.data.tag.CompoundData());
        var props = fi.dy.masa.malilib.render.InventoryOverlay.getInventoryPropsTemp(type, max);
        int columns = props.slotsPerRow;
        if (columns <= 0 || max <= 0) return;
        int rows = (int) Math.ceil((double) max / columns);
        int x = fi.dy.masa.malilib.util.GuiUtils.getScaledWindowWidth() / 2 - props.width / 2 + props.slotOffsetX;
        int y = fi.dy.masa.malilib.util.GuiUtils.getScaledWindowHeight() / 2 - props.height - 6
                - Math.max(0, rows - 6) * 18 + props.slotOffsetY;
        Set<Integer> disabled = Set.of();
    //#endif
        if (!"minihud".equals(modId) || previewData == null || inv == null || columns <= 0
                || !SchematicInventoryHighlights.isLocationContainer(previewData.be())) return;
        int count = max < 0 ? inv.getContainerSize() - start : Math.min(max, inv.getContainerSize() - start);
        var color = SchematicInventoryHighlights.highlightColor();
        for (int i = 0; i < count; i++) {
            int slot = start + i;
            if (disabled.contains(slot) || SchematicInventoryHighlights.isBoundPreviewSlot(ctx.mc(), previewData.be(), inv, slot)
                    || !SchematicInventoryMaterialListClient.shouldHighlightSlot(ctx.mc(), inv.getItem(slot))) continue;
            MaterialListHudRenderer.renderOutlinedBox(ctx, x + i % columns * 18, y + i / columns * 18, 16, 16,
                    color.withAlpha(.20F).intValue, color.withAlpha(.35F).intValue
                    //#if MC < 260100
                    , 1F
                    //#endif
            );
        }
    }
}
//#else
//$$ @org.spongepowered.asm.mixin.Pseudo
//$$ @org.spongepowered.asm.mixin.Mixin(targets = "fi.dy.masa.malilib.render.InventoryOverlayScreen", remap = false)
//$$ public abstract class MiniHudMaterialHighlightMixin {}
//#endif
