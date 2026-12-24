package ddstweak.feature;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SlotWidgetPresentation264ContractTest {
    private static String read(String name) throws Exception {
        return Files.readString(Path.of("src/main/java/ddstweak/mixin/feature",name+".java"));
    }

    @Test void creativeClearKeepsProtectionOnTheActualSlot() throws Exception {
        String screen=read("creativeclear/CreativeClearScreenMixin");
        assertTrue(screen.contains("ddstweak$clearHandle(widget==null?null:widget.slot(),input==ContainerInput.QUICK_MOVE,ci)"));
        assertTrue(screen.contains("slot==destroyItemSlot&&quickMove"));
        String render=read("creativeclear/CreativeClearRenderMixin");
        assertTrue(render.contains("@Mixin(SlotWidget.class)"));
        assertTrue(render.contains("method=\"extractWidgetRenderState\",at=@At(\"HEAD\")"));
        assertTrue(render.contains("CreativeClearProtection.marker(screen,widget.slot())"));
        assertTrue(render.contains("int x=widget.getX()+2,y=widget.getY()+2"));
        assertTrue(render.contains("@Mixin(AbstractContainerScreen.class)"));
    }

    @Test void candidateAuditFollowsSlotWidgetAndNativePortrait() throws Exception {
        String gradle=Files.readString(Path.of("common.gradle"));
        assertTrue(gradle.contains("report.v264WidgetTargets"));
        assertTrue(gradle.contains("candidate.calls > 0"));
        assertTrue(gradle.contains("report.v264InventoryPortraitEntry"));
        assertTrue(gradle.contains("report.v264PortraitConsumers"));
        assertTrue(gradle.contains("if (!problems.isEmpty())"));
        String scope=read("silentautoeat/InventoryPortraitScopeMixin");
        assertTrue(scope.contains("entity!=player||!SilentAutoEat.isPresentationActive(player)"));
        assertTrue(scope.contains("SilentAutoEatPresentation.withInventoryPortrait(player,"));
        assertTrue(scope.contains("EntityPortraitWidget;extractEntityInInventoryFollowsMouse"));
        String preview=read("silentautoeat/InventoryPreviewMixin");
        assertTrue(preview.contains("SilentAutoEatPresentation.inventoryPortraitPlayer()"));
        assertTrue(preview.contains("if(!(renderState instanceof ArmedEntityRenderState state))return;"));
        String presentation=Files.readString(Path.of("src/main/java/ddstweak/feature/silentautoeat/SilentAutoEatPresentation.java"));
        assertTrue(presentation.contains("finally{"));
        assertTrue(presentation.contains("if(previous==null)INVENTORY_PORTRAIT.remove();"));
        String screen=Files.readString(Path.of("src/main/java/ddstweak/integration/dds/playerinventory/screen/UnifiedPlayerInventoryScreen.java"));
        assertTrue(screen.contains("EntityPortraitWidget.extractEntityInInventoryFollowsMouse(g,"));
    }

    @Test void autoEatOnlyProjectsWidgetPresentation() throws Exception {
        String render=read("silentautoeat/ContainerScreenRenderMixin");
        assertTrue(render.contains("@Mixin(SlotWidget.class)"));
        assertTrue(render.contains("method={\"extractWidgetRenderState\",\"showTooltipWithItemInHand\"}"));
        assertTrue(render.contains("ItemStack upstream=original.call(slot)"));
        assertTrue(render.contains("method=\"extractTooltipForNextRenderPass\""));
        assertTrue(render.contains("method={\"updateTooltip\",\"updateTooltipNarration\"}"));
        assertTrue(render.contains("return original.call(provider,slot)"));
        assertTrue(render.contains("presented.isEmpty()?provider.forEmptySlot(slot):provider.forFilledSlot(slot,presented)"));
        assertFalse(render.contains("slot.set("));
        assertFalse(render.contains("setItem("));
        String input=read("silentautoeat/ContainerScreenInputMixin");
        assertTrue(input.contains("MinecraftCompat.hoveredSlot((AbstractContainerScreen<?>)(Object)this)"));
        assertTrue(input.contains("return slot!=null&&SilentAutoEat.shouldGuardSlotClick(minecraft,slot)"));
    }
}
