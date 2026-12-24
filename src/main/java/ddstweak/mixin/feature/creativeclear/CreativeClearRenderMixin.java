package ddstweak.mixin.feature.creativeclear;

import ddstweak.feature.creativeclear.CreativeClearProtection;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.Slot;
//#if MC >= 260400
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.gui.components.inventory.SlotWidget;
//#endif
//#if MC >= 260100
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//#elseif MC >= 12001
import net.minecraft.client.gui.GuiGraphics;
//#elseif MC >= 11600
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//$$ import net.minecraft.client.gui.GuiComponent;
//#else
//$$ import net.minecraft.client.gui.GuiComponent;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws a subtle square tint on protected slots before native items and decorations.
 * 在原版物品及数量等叠层之前绘制淡色方形底面。
 */
//#if MC >= 260400
//$$ @Mixin(SlotWidget.class)
//#else
@Mixin(AbstractContainerScreen.class)
//#endif
public abstract class CreativeClearRenderMixin {
    //#if MC >= 260400
    //$$ @Inject(method="extractWidgetRenderState",at=@At("HEAD"))
    //$$ private void ddstweak$protectedWidgetFace(GuiGraphicsExtractor graphics,CallbackInfo ci){
    //$$     if(!(ddstweak.platform.minecraft.MinecraftCompat.screen(Minecraft.getInstance()) instanceof CreativeModeInventoryScreen screen))return;
    //$$     SlotWidget widget=(SlotWidget)(Object)this;
    //$$     if(!widget.isActive()||!CreativeClearProtection.marker(screen,widget.slot()))return;
    //$$     int color=CreativeClearProtection.isEditing(screen)?0x30D85A5A:0x20C94A4A;
    //$$     // SlotWidget has a one-pixel border around the 16-pixel item.
    //$$     // Widget 有一像素外框，底色仍位于物品内部。
    //$$     int x=widget.getX()+2,y=widget.getY()+2;
    //$$     graphics.fill(x,y,x+14,y+14,color);
    //$$ }
    //#else
    //#if MC >= 260100
    //$$ @Inject(method="extractSlot",at=@At("HEAD"))
    //$$ private void ddstweak$protectedFace(GuiGraphicsExtractor graphics,Slot slot,int mouseX,int mouseY,CallbackInfo ci){
    //#elseif MC >= 12111
    @Inject(method="renderSlot",at=@At("HEAD"))
    private void ddstweak$protectedFace(GuiGraphics graphics,Slot slot,int mouseX,int mouseY,CallbackInfo ci){
    //#elseif MC >= 12001
    //$$ @Inject(method="renderSlot",at=@At("HEAD"))
    //$$ private void ddstweak$protectedFace(GuiGraphics graphics,Slot slot,CallbackInfo ci){
    //#elseif MC >= 11600
    //$$ @Inject(method="renderSlot",at=@At("HEAD"))
    //$$ private void ddstweak$protectedFace(PoseStack pose,Slot slot,CallbackInfo ci){
    //#else
    //$$ @Inject(method="renderSlot",at=@At("HEAD"))
    //$$ private void ddstweak$protectedFace(Slot slot,CallbackInfo ci){
    //#endif
        if(!((Object)this instanceof CreativeModeInventoryScreen)
                ||!CreativeClearProtection.marker((CreativeModeInventoryScreen)(Object)this,slot))return;
        // A faint square tint marks the slot without competing with its item icon.
        // 用低透明度方形底色标记槽位，不遮挡物品图标。
        int color=CreativeClearProtection.isEditing((CreativeModeInventoryScreen)(Object)this)
                ?0x30D85A5A:0x20C94A4A;
        int x1=slot.x+1,y1=slot.y+1,x2=slot.x+15,y2=slot.y+15;
        //#if MC >= 12001
        graphics.fill(x1,y1,x2,y2,color);
        //#elseif MC >= 11600
        //$$ GuiComponent.fill(pose,x1,y1,x2,y2,color);
        //#else
        //$$ GuiComponent.fill(x1,y1,x2,y2,color);
        //#endif
    }
    //#endif
}
