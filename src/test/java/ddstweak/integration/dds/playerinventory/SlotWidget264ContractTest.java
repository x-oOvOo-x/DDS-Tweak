package ddstweak.integration.dds.playerinventory;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SlotWidget264ContractTest {
    private static String read(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/ddstweak",path));
    }

    @Test void mirrorRetainsSlotsAndUsesExplicitSections() throws Exception {
        String menu=read("integration/dds/playerinventory/menu/UnifiedPlayerInventoryMirrorMenu.java");
        assertTrue(menu.contains("new Slot(target,index,-1000,-1000,Slot.Section.CONTAINER)"));
        assertTrue(menu.contains("new Slot(viewer,c+(r+1)*9,8+c*18,mainY+r*18,Slot.Section.INVENTORY)"));
        assertTrue(menu.contains("new Slot(viewer,c,8+c*18,hotbarY,Slot.Section.HOTBAR)"));
        assertTrue(menu.contains("super(c,index,x,y,Slot.Section.EQUIPMENT)"));
        assertTrue(menu.contains("new Slot(target,index,-1000,-1000)"));
    }

    @Test void hiddenSlotsNeverBecomeInteractiveWidgets() throws Exception {
        String screen=read("integration/dds/playerinventory/screen/UnifiedPlayerInventoryScreen.java");
        int start=screen.indexOf("public void updateSlotWidgets()");
        int end=screen.indexOf("//#else",start);
        assertTrue(start>=0 && end>start);
        String body=screen.substring(start,end);
        int guard=body.indexOf("if(slot.x<0||slot.y<0)continue;");
        int add=body.indexOf("widgets.add(new SlotWidget(slot,");
        int install=body.indexOf("setSlotWidgets(widgets)");
        assertTrue(guard>=0 && guard<add && add<install);
        assertFalse(body.contains("menu.slots.remove"));
        assertTrue(screen.contains("topPos+=TOOLBAR_HEIGHT;updateSlotWidgets();initEnder()"));
        assertTrue(screen.contains("getHoveredSlot()!=null||getFocusedSlotWidget()!=null"));
        assertTrue(screen.contains("Slot slot=widget==null?null:widget.slot()"));
        assertTrue(screen.contains("super.slotClicked(widget,slotId,button,type)"));
    }

    @Test void qcaUsesActualWidgetBoundsButReturnsOriginalMenuSlot() throws Exception {
        String mixin=read("mixin/integration/dds/qca/ContainerScreenInputMixin.java");
        assertTrue(mixin.contains("return MinecraftCompat.hoveredSlot(screen);"));
        assertFalse(mixin.contains("screen.children()"));
        assertFalse(mixin.contains("SlotGroup"));
        assertTrue(mixin.contains("Slot slot=ddsTweak$getSlot(mouseX,mouseY);"));
        assertTrue(mixin.contains("menu.slots.indexOf(slot)"));

        String access=read("mixin/fakeplayer/AbstractContainerScreenAccessor.java");
        assertTrue(access.contains("@Invoker(\"getHoveredSlot\") SlotWidget ddsTweak$invokeHoveredSlot();"));
        assertFalse(access.contains("default Slot"),"Accessor mixins targeting classes cannot contain default methods");
        assertTrue(access.contains("@Accessor(\"hoveredSlot\") Slot ddsTweak$getHoveredSlot();"));

        String compat=read("platform/minecraft/MinecraftCompat.java");
        assertTrue(compat.contains("public static Slot hoveredSlot(AbstractContainerScreen<?> screen)"));
        assertTrue(compat.contains("var widget=access.ddsTweak$invokeHoveredSlot();"));
        assertTrue(compat.contains("return widget==null?null:widget.slot();"));
        assertTrue(compat.contains("return access.ddsTweak$getHoveredSlot();"));

        for(String path:new String[]{
                "integration/dds/fakeplayer/client/ipn/DdsIpnCompat.java",
                "integration/ommc/OmmcSortCompatibility.java",
                "mixin/feature/silentautoeat/ContainerScreenInputMixin.java",
                "mixin/integration/itemscroller/InventoryUtilsMixin.java"}){
            String caller=read(path);
            assertTrue(caller.contains("MinecraftCompat.hoveredSlot("),path);
            assertFalse(caller.contains("ddsTweak$getHoveredSlot()"),path);
        }
    }
}
