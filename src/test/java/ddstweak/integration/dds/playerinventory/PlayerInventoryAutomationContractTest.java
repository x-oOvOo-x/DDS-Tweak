package ddstweak.integration.dds.playerinventory;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

final class PlayerInventoryAutomationContractTest{
    private static final Path ROOT=Path.of("").toAbsolutePath(),JAVA=ROOT.resolve("src/main/java");

    @Test void ipnStorageAreaSupportsNonContiguousProviderRanges()throws IOException{
        String compat=read("ddstweak/integration/dds/fakeplayer/client/ipn/DdsIpnCompat.java");
        assertTrue(compat.contains("storageIndices"));
        assertTrue(compat.contains("PlayerInventorySlotPolicy.targetStorageSlots(menu)"));
        assertTrue(compat.contains("PlayerInventorySlotPolicy.targetSortableRange(menu,hovered)"));
        assertTrue(compat.contains("indices=sortable?sortIndices(menu):storageIndices(menu)"));
    }

    @Test void itemScrollerDragCancellationIsDeclaredForEveryPreprocessedBranch()throws IOException{
        String mixin=read("ddstweak/mixin/integration/itemscroller/InventoryUtilsMixin.java");
        // The HEAD handler calls cir.setReturnValue(true) on guarded drag callbacks.
        // Without cancellable=true Mixin crashes at runtime with CancellationException.
        assertTrue(mixin.contains("@Inject(method=\"dragMoveItems\",at=@At(\"HEAD\"),cancellable=true,require=1,remap=false)"));
        assertTrue(mixin.contains("//$$ @Inject(method=\"dragMoveItems\",at=@At(\"HEAD\"),cancellable=true,require=0,remap=false)"));
        assertTrue(mixin.contains("ItemScrollerDirectTransfer.suppressDrag"));
        assertTrue(mixin.contains("cir.setReturnValue(true)"));
        assertFalse(mixin.contains("@Inject(method=\"dragMoveItems\",at=@At(\"HEAD\"),require="));
    }

    @Test void itemScrollerGatewayOnlyUsesExplicitPickupDestinations()throws IOException{
        String compat=read("ddstweak/mixin/integration/itemscroller/ItemScrollerAccessorUtilsMixin.java");
        String config=Files.readString(ROOT.resolve("src/main/resources/dds-tweak.mixins.json"));
        String direct=read("ddstweak/integration/dds/playerinventory/ItemScrollerDirectTransfer.java");
        String policy=read("ddstweak/integration/dds/playerinventory/PlayerInventorySlotPolicy.java");
        assertTrue(compat.contains("PlayerInventorySlotPolicy.allowsAutomaticClick"));
        assertTrue(compat.contains("ddsTweak$tryManualEquipmentQuickMove(actual)"));
        assertTrue(compat.contains("button==0"));
        assertTrue(compat.contains("MinecraftCompat.shiftDown(Minecraft.getInstance())"));
        assertTrue(compat.contains("itemscroller_manual_equipment"));
        assertTrue(compat.indexOf("ddsTweak$tryManualEquipmentQuickMove(actual)")
                <compat.indexOf("!PlayerInventorySlotPolicy.allowsAutomaticClick(menu,actual)"));
        assertTrue(compat.contains("ItemScrollerDirectTransfer.moveSingle(menu,actual)"));
        assertTrue(compat.contains("ci.cancel()"));
        assertTrue(config.contains("integration.itemscroller.ItemScrollerAccessorUtilsMixin"));
        assertTrue(direct.contains("ItemScrollerMovePlanner.plan(sources,targets)"));
        assertTrue(direct.contains("ClickType.PICKUP"));
        assertTrue(direct.contains("ContainerInput.PICKUP"));
        assertFalse(direct.contains("ClickType.QUICK_MOVE"));
        assertFalse(direct.contains("ContainerInput.QUICK_MOVE"));
        assertTrue(policy.contains("PlayerInventorySlotRole.VIEWER_MAIN"));
        assertTrue(policy.contains("directMoveDestinations"));
    }

    @Test void itemScrollerUsesSemanticHoveredRangesAndCapabilityGate()throws IOException{
        String mixin=read("ddstweak/mixin/integration/itemscroller/InventoryUtilsMixin.java");
        assertTrue(mixin.contains("PlayerInventorySlotPolicy.sortableRange(menu,slot)"));
        assertTrue(mixin.contains("ItemScrollerDirectTransfer.moveMatching(menu,id)"));
        assertTrue(mixin.contains("PlayerInventoryInteractionCapability.CARRIED_SCRATCH_SWAP"));
    }

    @Test void enderIpnButtonsShareTheDefaultHorizontalAnchor()throws IOException{
        String hints=read("ddstweak/mixin/integration/inventoryprofilesnext/UnifiedPlayerEnderChestScreenIpnHintsMixin.java");
        assertTrue(hints.contains("IPNButton.MOVE_TO_CONTAINER,bottom=8"));
        assertFalse(hints.contains("horizontalOffset=24"));
    }

    @Test void enderToolbarOnlyExposesSneakAndDisconnect()throws IOException{
        String screen=read("ddstweak/integration/dds/playerinventory/screen/UnifiedPlayerInventoryScreen.java");
        int start=screen.indexOf("private void initEnder()"),end=screen.indexOf("private EditBox createIntervalBox",start);
        assertTrue(start>=0&&end>start);
        String ender=screen.substring(start,end);
        assertTrue(screen.contains("ENDER_SNEAK_X=7,ENDER_DISCONNECT_X=29"));
        assertTrue(ender.contains("PlayerInventoryAction.TOGGLE_SNEAK"));
        assertTrue(ender.contains("ENDER_DISCONNECT_X"));
        assertTrue(ender.contains("PlayerInventoryAction.DISCONNECT"));
        assertFalse(ender.contains("PlayerInventoryAction.ENDER_DROP_ALL"));
        assertFalse(ender.contains("PlayerInventoryAction.ENDER_STORE_ALL"));
        assertFalse(ender.contains("PlayerInventoryAction.ENDER_TAKE_ALL"));
    }

    @Test void mouseButtonsUseGlfwAtThe12111RootAndSdlOnlyFor263()throws IOException{
        String screen=read("ddstweak/integration/dds/playerinventory/screen/UnifiedPlayerInventoryScreen.java").replace("\r\n","\n");
        assertTrue(screen.contains("private static boolean leftClick(int button){\n"
                +"        //#if MC >= 260300\n"
                +"        //$$ return button==1;\n"
                +"        //#else\n"
                +"        return button==0;\n"
                +"        //#endif"));
        assertTrue(screen.contains("private static boolean rightClick(int button){\n"
                +"        //#if MC >= 260300\n"
                +"        //$$ return button==3;\n"
                +"        //#else\n"
                +"        return button==1;\n"
                +"        //#endif"));
        assertTrue(screen.contains("if(leftClick(button)){if(supported(b))b.press();return true;}"));
        assertTrue(screen.contains("PlayerInventoryAction once=onceAction(b);"));
        assertTrue(screen.contains("if(once!=null&&canUse(once))sendOnce(once);"));
    }

    @Test void shiftQuickMoveRoutesThroughNativeSlotClickAndUsesExactPickups()throws IOException{
        String screen=read("ddstweak/integration/dds/playerinventory/screen/UnifiedPlayerInventoryScreen.java")
                .replace("\r\n","\n");
        // QUICK_MOVE is resolved by AbstractContainerScreen and provides the exact source menu slot.
        assertTrue(screen.contains("type==ContainerInput.QUICK_MOVE&&button==0&&MinecraftCompat.shiftDown(minecraft)&&ddsTweak$tryManualEquipmentQuickMove(slotId)"));
        assertTrue(screen.contains("type==ClickType.QUICK_MOVE&&button==0&&MinecraftCompat.shiftDown(minecraft)&&ddsTweak$tryManualEquipmentQuickMove(slotId)"));
        assertTrue(screen.contains("public boolean ddsTweak$tryManualEquipmentQuickMove(int sourceId)"));
        assertFalse(screen.contains("tryManualShiftEquipment"));
        assertFalse(screen.contains("inside(mouseX,mouseY,leftPos+slot.x-1,topPos+slot.y-1,18,18)"));
        assertTrue(screen.contains("PlayerInventorySlotPolicy.isQuickEquipSourceRole(role)"));
        assertTrue(screen.contains("role==PlayerInventorySlotRole.EQUIPMENT"));
        assertTrue(screen.contains("menu.viewerMainStart();id<menu.viewerEnd();id++"));
        assertTrue(screen.contains("candidate.mayPlace(stack)"));
        assertTrue(screen.contains("pickup(sourceId,0)"));
        assertTrue(screen.contains("pickup(destinationId,returnRemainder?1:0)"));
        assertTrue(screen.contains("if(returnRemainder)pickup(sourceId,0)"));
        assertTrue(screen.contains("handleContainerInput(menu.containerId,menuId,button,ContainerInput.PICKUP"));
        assertTrue(screen.contains("handleInventoryMouseClick(menu.containerId,menuId,button,ClickType.PICKUP"));
        assertTrue(screen.contains("quick_move_slot_click"));
        assertTrue(screen.contains("blocksInvalidEquipmentPlacement(slot,button,type==ContainerInput.SWAP)"));
        assertTrue(screen.contains("blocksInvalidEquipmentPlacement(slot,button,type==ClickType.SWAP)"));
        assertTrue(screen.contains("if(swap){"));
        assertTrue(screen.contains("if(button<0||button>40)return true;"));
        assertTrue(screen.contains("ItemStack incoming=MinecraftCompat.playerInventory(minecraft).getItem(button)"));
        assertTrue(screen.contains("return !incoming.isEmpty()&&!slot.mayPlace(incoming)"));
        assertTrue(screen.contains("return !carried.isEmpty()&&!slot.mayPlace(carried)"));

        String menu=read("ddstweak/integration/dds/playerinventory/menu/UnifiedPlayerInventoryMirrorMenu.java");
        assertTrue(menu.contains("private final EquipmentSlot equipmentSlot"));
        assertTrue(menu.contains("@Override public boolean mayPlace(ItemStack stack)"));
        assertTrue(menu.contains("MinecraftCompat.equipmentSlotForItem(stack,Minecraft.getInstance().player)==equipmentSlot"));
        assertTrue(menu.contains("equipmentSlot==EquipmentSlot.OFFHAND"));
        assertTrue(menu.contains("@Override public int getMaxStackSize(){return equipmentSlot==EquipmentSlot.OFFHAND?super.getMaxStackSize():1;}"));

        String compat=read("ddstweak/platform/minecraft/MinecraftCompat.java");
        assertTrue(compat.contains("public static EquipmentSlot equipmentSlotForItem(ItemStack stack,Player player)"));
        assertTrue(compat.contains("return player.getEquipmentSlotForItem(stack);"));
        assertTrue(compat.contains("LivingEntity.getEquipmentSlotForItem(stack)"));
        assertTrue(compat.contains("Mob.getEquipmentSlotForItem(stack)"));
    }

    @Test void continuousButtonsRestoreRightClickOnceAndStableIntervalEditing()throws IOException{
        String screen=read("ddstweak/integration/dds/playerinventory/screen/UnifiedPlayerInventoryScreen.java");
        String action=read("ddstweak/integration/dds/playerinventory/PlayerInventoryAction.java");
        assertTrue(action.contains("ATTACK_ONCE"));
        assertTrue(action.contains("USE_ONCE"));
        assertTrue(screen.contains("pressActionButton(e.x(),e.y(),button)"));
        assertTrue(screen.contains("ICON_ATTACK_CONTINUOUS?PlayerInventoryAction.ATTACK_ONCE"));
        assertTrue(screen.contains("ICON_USE_CONTINUOUS?PlayerInventoryAction.USE_ONCE"));
        assertTrue(screen.contains("lastAttackInterval=v"));
        assertTrue(screen.contains("lastUseInterval=v"));
        assertTrue(screen.contains("(long)readInterval(box)+delta"));
        assertTrue(screen.contains("ONCE_FEEDBACK_NANOS=220_000_000L"));
        assertTrue(screen.contains("onceFeedback(b)"));
        assertTrue(screen.contains("attackOnceFeedbackUntil=until"));
        assertTrue(screen.contains("useOnceFeedbackUntil=until"));
        assertTrue(screen.contains("menu.predictAttackOnce()"));
        assertTrue(screen.contains("menu.predictUseOnce()"));
        String menu=read("ddstweak/integration/dds/playerinventory/menu/UnifiedPlayerInventoryMirrorMenu.java");
        assertTrue(menu.contains("predictAttackOnce(){if(supports(PlayerInventoryAction.ATTACK_ONCE)"));
        assertTrue(menu.contains("predictUseOnce(){if(supports(PlayerInventoryAction.USE_ONCE)"));
    }

    @Test void changingTicksInContinuousModeIntentionallySwitchesToInterval()throws IOException{
        String screen=read("ddstweak/integration/dds/playerinventory/screen/UnifiedPlayerInventoryScreen.java");
        assertTrue(screen.contains("if(mode!=PlayerInventoryBehaviorV1.MODE_NONE)selectInterval(attack,v)"));
        assertTrue(screen.contains("setFieldValue(box,v);rememberInterval(attack,v)"));
        assertTrue(screen.contains("ATTACK_INTERVAL:PlayerInventoryAction.USE_INTERVAL"));
        assertTrue(screen.contains("if(send(action,v))"));
        assertTrue(screen.contains("menu.predictAttackInterval(v)"));
        assertTrue(screen.contains("menu.predictUseInterval(v)"));
    }

    @Test void continuousTooltipShowsPrimaryCommandThenOnceCommand()throws IOException{
        String screen=read("ddstweak/integration/dds/playerinventory/screen/UnifiedPlayerInventoryScreen.java");
        assertTrue(screen.contains("lines.add(TooltipLine.description(noExactStop?tr("));
        assertTrue(screen.contains(":button.tooltip()));"));
        assertTrue(screen.contains("PlayerInventoryAction.ATTACK_CONTINUOUS:PlayerInventoryAction.USE_CONTINUOUS"));
        int primary = screen.indexOf("appendCommandTooltip(lines,noExactStop?PlayerInventoryAction.STOP_ALL:button.isSelected()?action:continuous,0)");
        assertTrue(primary >= 0, "Missing primary command preview");
        int spacer = screen.indexOf("lines.add(TooltipLine.spacer())", primary);
        assertTrue(spacer > primary, "Missing spacer after the primary command");
        int useOnce = screen.indexOf("MouseButtonHint.RIGHT.label(tr(\"dds-tweak.fakeplayer.action.use_once_hint\"))", spacer);
        int attackOnce = screen.indexOf("MouseButtonHint.RIGHT.label(tr(\"dds-tweak.fakeplayer.action.attack_once_hint\"))", spacer);
        int onceCommand = screen.indexOf("appendCommandTooltip(lines,once,0)", spacer);
        assertTrue(useOnce > spacer && attackOnce > spacer && onceCommand > Math.max(useOnce, attackOnce),
                "Both right-click hints must precede the once command preview");
        assertTrue(screen.contains("lines.add(TooltipLine.command(MinecraftCompat.grayLiteral(\"/\"+command)))"));
        assertFalse(screen.contains("dds-tweak.fakeplayer.action.once_replaces"));
    }

    @Test void unsupportedActionsUseTwoTooltipLinesWithGrayStatus()throws IOException{
        String screen=read("ddstweak/integration/dds/playerinventory/screen/UnifiedPlayerInventoryScreen.java");
        String compat=read("ddstweak/platform/minecraft/MinecraftCompat.java");
        assertTrue(screen.contains("Arrays.asList(TooltipLine.description(b.tooltip()),TooltipLine.description(unavailableReason(buttonAction(b))))"));
        assertTrue(screen.contains("dds-tweak.fakeplayer.action.target_unresolved"));
        assertTrue(screen.contains("dds-tweak.fakeplayer.action.exact_stop_unavailable"));
        assertFalse(screen.contains("tr(\"dds-tweak.fakeplayer.action.unavailable\",b.tooltip())"));
        assertTrue(compat.contains("grayTranslatable"));
        assertTrue(compat.contains("withStyle(ChatFormatting.GRAY)"));
    }

    private static String read(String path)throws IOException{return Files.readString(JAVA.resolve(path));}
}
