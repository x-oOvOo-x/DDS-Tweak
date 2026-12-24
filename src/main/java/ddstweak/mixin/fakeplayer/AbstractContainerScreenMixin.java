package ddstweak.mixin.fakeplayer;

import ddstweak.integration.org.playerinventory.OrgPlayerInventoryOpenIntent;
import ddstweak.integration.provider.ProviderPlayerInventoryScreenCoordinator;
//#if MC >= 12111
//$$ import ddstweak.integration.dds.schematicinventory.SchematicInventoryPassiveCapture;
//#endif
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Clears per-menu fake-player state when a container closes.
// 容器关闭时清理该菜单对应的假人状态。
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin{
    @Shadow @Final protected AbstractContainerMenu menu;
    //#if MC >= 12111
    //$$ @org.spongepowered.asm.mixin.Unique private int ddstweak$inventoryCaptureTicks;
    //#endif

    //#if MC >= 11700
    @Inject(method="containerTick",at=@At("TAIL"))
    private void ddsTweak$upgradeProviderPlayerInventory(CallbackInfo ci){
        ProviderPlayerInventoryScreenCoordinator.tryUpgradeCurrent();
        //#if MC >= 12111
        //$$ if (++ddstweak$inventoryCaptureTicks >= 20) {
        //$$     ddstweak$inventoryCaptureTicks = 0;
        //$$     SchematicInventoryPassiveCapture.capture(menu);
        //$$ }
        //#endif
    }
    //#else
    //$$ @Inject(method="tick",at=@At("TAIL"))
    //$$ private void ddsTweak$upgradeProviderPlayerInventory(CallbackInfo ci){
    //$$     ProviderPlayerInventoryScreenCoordinator.tryUpgradeCurrent();
    //$$ }
    //#endif

    //#if MC >= 11602
    @Inject(method="onClose",at=@At("TAIL"))
    private void ddsTweak$clearProviderPlayerInventorySession(CallbackInfo ci){
        OrgPlayerInventoryOpenIntent.close(menu.containerId);
        //#if MC >= 12111
        //$$ SchematicInventoryPassiveCapture.capture(menu);
        //#endif
    }
    //#else
    //$$ @Inject(method="removed",at=@At("TAIL"))
    //$$ private void ddsTweak$clearProviderPlayerInventorySession(CallbackInfo ci){
    //$$     OrgPlayerInventoryOpenIntent.close(menu.containerId);
    //$$ }
    //#endif
}
