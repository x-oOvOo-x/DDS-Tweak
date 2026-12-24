package ddstweak.feature.materialsupply;

import ddstweak.mixin.integration.printer.BiliXWhitePrinterStockMixin;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Static optional-mod compatibility contract; does not assert live Printer gameplay.
 * 可选打印机的源码合同；不能替代实际打印实测。
 */
final class MaterialSupplyPrinterContractTest {
    private static String read(String path) throws Exception {
        Path root=Path.of("").toAbsolutePath();
        while(root!=null&&!Files.isRegularFile(root.resolve("src/main/java/ddstweak/feature/materialsupply/MaterialSupplySmsClient.java")))
            root=root.getParent();
        assertNotNull(root);
        return Files.readString(root.resolve(path));
    }

    @Test void prepareEntryHookUsesReturnableCallbackForPrinterResult() throws Exception {
        assertNotNull(BiliXWhitePrinterStockMixin.class.getDeclaredMethod(
                "ddstweak$tracePrepareEntry",Object.class,Item.class,
                boolean.class,boolean.class,CallbackInfoReturnable.class));
        assertNotNull(BiliXWhitePrinterStockMixin.class.getDeclaredMethod(
                "ddstweak$tracePrepareResult",Object.class,Item.class,
                boolean.class,boolean.class,CallbackInfoReturnable.class));
    }

    @Test void printerSmsStartsForMissingMaterialAndReserveTopUp() {
        assertTrue(MaterialSupplyRetryPolicy.shouldRequestPrinterShortage(
                "MATERIAL_UNAVAILABLE","missing_material",false,true));
        assertTrue(MaterialSupplyRetryPolicy.shouldRequestPrinterShortage(
                "MATERIAL_UNAVAILABLE","reserve_limit",false,true));
        assertFalse(MaterialSupplyRetryPolicy.shouldRequestPrinterShortage(
                "MATERIAL_UNAVAILABLE","waiting_retrieval",false,true));
        assertFalse(MaterialSupplyRetryPolicy.shouldRequestPrinterShortage(
                "MATERIAL_UNAVAILABLE","missing_material",true,true));
        assertFalse(MaterialSupplyRetryPolicy.shouldRequestPrinterShortage(
                "MATERIAL_UNAVAILABLE","missing_material",false,false));
        assertFalse(MaterialSupplyRetryPolicy.shouldRequestPrinterShortage(
                "DEFERRED","missing_material",false,true));
    }

    @Test void nativePrinterOwnsPlacementAndDdsOnlyFundsStock() throws Exception {
        String sms=read("src/main/java/ddstweak/feature/materialsupply/MaterialSupplySmsClient.java");
        String adapter=read("src/main/java/ddstweak/integration/printer/MaterialSupplyPrinterCompat.java");
        String mixin=read("src/main/java/ddstweak/mixin/integration/printer/BiliXWhitePrinterStockMixin.java");
        assertTrue(sms.contains("public static void onPrinterShortage("));
        assertTrue(sms.contains("PRINTER_NO_MATERIAL_RETRY_NANOS"));
        assertTrue(sms.contains("PRINTER_NO_MATERIAL_NOTICE_NANOS"));
        assertTrue(sms.contains("reason=no_material_cooldown"));
        assertTrue(sms.contains("if(pendingPath==PlacementPath.PRINTER)"));
        assertTrue(sms.contains("printerSyncDeadlineNanos"));
        assertTrue(adapter.contains("nativeSourceBusyReason()"));
        assertTrue(adapter.contains("RuntimeAccess"));
        assertTrue(adapter.contains("hasPendingMaterialRequest"));
        assertTrue(adapter.contains("inventorySwitchGuard"));
        assertFalse(adapter.contains("QUICK_SHULKER"));
        assertTrue(adapter.contains("MaterialSupplyRetryPolicy.shouldRequestPrinterShortage"));
        assertTrue(adapter.contains("printerStatusReason(plan)"));
        assertTrue(adapter.contains("if(\"MATERIAL_UNAVAILABLE\".equals(event))"));
        assertTrue(adapter.contains("lastReason"));
        assertTrue(adapter.contains("skip_non_requestable_state"));
        assertTrue(adapter.contains("\"MATERIAL_UNAVAILABLE\".equals(event)"));
        assertTrue(adapter.contains("boxedFallback!=null"));
        assertTrue(adapter.contains("MaterialSupplySmsClient.onPrinterShortage(target,candidate)"));
        assertTrue(adapter.contains("warehousePlace(plan)"));
        assertTrue(adapter.contains("nativeSourceBusyReason()"));
        assertTrue(adapter.contains("native_provider_pending"));
        assertTrue(adapter.contains("printer_diagnostic"));
        assertFalse(adapter.contains("onPrinterInventoryObserved(player)"));
        assertTrue(sms.contains("preferLegacySinglePrinterRequest"));
        assertTrue(sms.contains("pendingPrinterInventoryCountBefore"));
        assertTrue(sms.contains("inventoryCountIncreased"));
        assertTrue(sms.contains("retryWithNewRequestId(status)"));
        assertTrue(sms.contains("SMART_REFILL_TRACKER.nextCount(itemId,now,limit)"));
        assertTrue(sms.contains("SMART_REFILL_TRACKER.recordSuccess(itemId,now)"));
        assertFalse(adapter.contains("QuickShulkerUtils"));
        assertFalse(adapter.contains("RemoteContainerUtils"));
        assertTrue(mixin.contains("PrintPlacementMaterials"));
        assertTrue(mixin.contains("@Inject(method=\"prepare\""));
        assertTrue(mixin.contains("MaterialSupplyPrinterCompat.onPrepareResult"));
        assertFalse(mixin.contains("WrapOperation"));
        assertTrue(adapter.contains("printer_prepare_hook_active"));
        assertTrue(adapter.contains("prepare_result_"));
        assertTrue(sms.contains("tracePrinter(\"request_sent\""));
        assertTrue(sms.contains("tracePrinter(\"request_result\""));
        assertTrue(sms.contains("tracePrinter(\"request_timeout\""));
        assertTrue(adapter.contains("requiredStackPredicate(plan)"));
        assertTrue(adapter.contains("firstBlockStack(plan)"));
        assertFalse(adapter.contains("onMissingMatchingStack"));
        assertFalse(mixin.contains("return true;"));
    }

    @Test void predicateBasedPrinterSelectionRequestsOnlyMatchingDefaultBlockStacks() throws Exception {
        String adapter=read("src/main/java/ddstweak/integration/printer/MaterialSupplyPrinterCompat.java");
        String mixin=read("src/main/java/ddstweak/mixin/integration/printer/BiliXWhitePrinterStockMixin.java");
        assertTrue(adapter.contains("requiredStackPredicate(Object plan)"));
        assertTrue(adapter.contains("matchingBlockStack(plan,predicate,requiredCreativeStack(plan))"));
        assertTrue(adapter.contains("requiredItems(Object plan)"));
        assertTrue(adapter.contains("predicate.test(candidate)"));
        assertTrue(adapter.contains("ItemStack.matches(candidate,new ItemStack(candidate.getItem(),1))"));
    }

    @Test void overlayBatchSkipsEmptyRenderContexts() throws Exception {
        String renderer=read("src/main/java/ddstweak/core/world/overlay/WorldOverlayBlockRenderer.java");
        assertTrue(renderer.contains("private boolean hasFillGeometry;"));
        assertTrue(renderer.contains("private boolean hasOutlineGeometry;"));
        assertTrue(renderer.contains("if (hasFillGeometry) drawContext(fillContext);"));
        assertTrue(renderer.contains("if (hasOutlineGeometry) drawContext(outlineContext);"));
    }

    @Test void optionalMixinRequiresInstalledMatchingPrinterAndVersion() throws Exception {
        String plugin=read("src/main/java/ddstweak/mixin/DdsTweakMixinConfigPlugin.java");
        String mixins=read("src/main/resources/dds-tweak.mixins.json");
        assertTrue(plugin.contains("ddstweak.mixin.integration.printer."));
        assertTrue(plugin.contains("game.startsWith(\"1.21.\")"));
        assertTrue(plugin.contains("FabricLoader.getInstance().isModLoaded(\"litematica-printer\")"));
        assertTrue(mixins.contains("integration.printer.BiliXWhitePrinterStockMixin"));
    }
}
