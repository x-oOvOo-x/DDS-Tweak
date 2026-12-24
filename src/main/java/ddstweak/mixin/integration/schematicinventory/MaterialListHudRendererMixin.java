package ddstweak.mixin.integration.schematicinventory;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

//#if MC >= 12111
import ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialListClient;
import ddstweak.integration.dds.schematicinventory.SchematicInventoryHighlights;
import ddstweak.integration.dds.schematicinventory.SchematicInventoryData;
import fi.dy.masa.litematica.util.InventoryUtils;
import fi.dy.masa.litematica.materials.MaterialListBase;
import fi.dy.masa.litematica.materials.MaterialListEntry;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#endif

@Pseudo
@Mixin(targets = "fi.dy.masa.litematica.materials.MaterialListHudRenderer", remap = false)
public abstract class MaterialListHudRendererMixin {
    //#if MC >= 12111
    @Shadow @Final protected MaterialListBase materialList;
    @Shadow protected long lastUpdateTime;
    @Unique private long dds$hudRevision;

    // The native looked-at-item overlay must not bypass DT's shortage and focus filters.
    @Inject(method = "highlightSlotsWithItem", at = @At("HEAD"), cancellable = true, remap = false)
    private static void dds$useWarehouseSlotHighlights(CallbackInfo ci) {
        if (SchematicInventoryMaterialListClient.managesSlotHighlights(Minecraft.getInstance())) ci.cancel();
    }
    
    //#if MC >= 260100
    //$$ @Redirect(method = "highlightSlotsWithItem", at = @At(value = "INVOKE",
            //$$ target = "Lfi/dy/masa/litematica/util/InventoryUtils;doesShulkerBoxContainItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"), remap = false)
    //$$ private static boolean dds$extendNestedSlotMatch(ItemStack stack, ItemStack target) {
        //$$ return InventoryUtils.doesShulkerBoxContainItem(stack, target)
                //$$ || SchematicInventoryHighlights.matchesNested(stack, target);
    //$$ }
    //#endif

    @Inject(method = "getFormattedCountString", at = @At("RETURN"), cancellable = true, remap = false)
    private void dds$appendWarehouseStatus(int count, int maxStackSize, CallbackInfoReturnable<String> cir) {
        cir.setReturnValue(cir.getReturnValue() + SchematicInventoryMaterialListClient.hudStatusSuffix());
    }
    
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, remap = false)
    private void dds$beginHudRender(CallbackInfoReturnable<Integer> cir) {
        Minecraft mc = Minecraft.getInstance();
        // Vanilla still renders frames while the integrated server saves after level teardown.
        // 退出世界后保存等待期间仍会渲染帧，不得回退显示旧投影的原始缺失量。
        if ((mc.level == null || mc.player == null || mc.getConnection() == null)
                && SchematicInventoryData.enabled()) {
            SchematicInventoryMaterialListClient.clearHudEntry();
            lastUpdateTime = 0;
            cir.setReturnValue(0);
            return;
        }
        SchematicInventoryMaterialListClient.beginHudRender(materialList);
        long revision = SchematicInventoryMaterialListClient.hudRevision(materialList);
        if (revision != dds$hudRevision) {
            dds$hudRevision = revision;
            lastUpdateTime = 0;
        }
    }

    // Filter the final local list after both producer branches and native sorting; wrappers may skip the original call.
    // 两条取数分支汇合并完成原生排序后再筛选，避免第三方包装跳过原调用。
    @ModifyVariable(method = "render", at = @At(value = "LOAD", ordinal = 0),
            slice = @Slice(from = @At(value = "INVOKE", target = "Ljava/util/List;sort(Ljava/util/Comparator;)V")),
            ordinal = 0, require = 1, allow = 1, remap = false)
    private List<MaterialListEntry> dds$warehouseHudRows(List<MaterialListEntry> rows) {
        return SchematicInventoryMaterialListClient.hudMissingRows(materialList, rows);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE",
            target = "Lfi/dy/masa/litematica/materials/MaterialListHudRenderer;getFormattedCountString(II)Ljava/lang/String;"),
            index = 0, require = 2, remap = false)
    private int dds$warehouseHudCount(int original) {
        return SchematicInventoryMaterialListClient.hudFormattedCount(original);
    }
    
    @Inject(method = "render", at = @At("RETURN"), remap = false)
    private void dds$clearHudEntry(CallbackInfoReturnable<Integer> cir) {
        SchematicInventoryMaterialListClient.clearHudEntry();
    }
    //#endif
}
