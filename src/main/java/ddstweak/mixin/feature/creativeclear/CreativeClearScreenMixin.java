package ddstweak.mixin.feature.creativeclear;

import ddstweak.gui.MouseButtonHint;
import ddstweak.feature.creativeclear.CreativeClearProtection;
import ddstweak.mixin.fakeplayer.AbstractContainerScreenAccessor;
import ddstweak.platform.minecraft.MinecraftCompat;
import ddstweak.platform.minecraft.ScreenRenderCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
//#if MC >= 260100
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//#elseif MC >= 12000
import net.minecraft.client.gui.GuiGraphics;
//#elseif MC >= 11600
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.Slot;
//#if MC >= 260400
//$$ import net.minecraft.client.gui.components.inventory.SlotWidget;
//#endif
//#if MC >= 260100
//$$ import net.minecraft.world.inventory.ContainerInput;
//#else
import net.minecraft.world.inventory.ClickType;
//#endif
//#if MC >= 12109
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Captures creative editing before native and QCA inventory gestures.
 * 在原版和 QCA 背包手势之前捕获保护编辑。
 */
@Mixin(value=CreativeModeInventoryScreen.class,priority=1200)
public abstract class CreativeClearScreenMixin {
    @Shadow private Slot destroyItemSlot;
    @Unique private int ddstweak$clearConsumedButton=-1;

    @Unique private CreativeModeInventoryScreen ddstweak$clearScreen(){
        return (CreativeModeInventoryScreen)(Object)this;
    }

    //#if MC >= 260400
    //$$ @Inject(method="slotClicked",at=@At("HEAD"),cancellable=true)
    //$$ private void ddstweak$clearBulk(SlotWidget widget,int slotId,int button,ContainerInput input,CallbackInfo ci){
    //$$     ddstweak$clearHandle(widget==null?null:widget.slot(),input==ContainerInput.QUICK_MOVE,ci);
    //$$ }
    //#elseif MC >= 260100
    //$$ @Inject(method="slotClicked",at=@At("HEAD"),cancellable=true)
    //$$ private void ddstweak$clearBulk(Slot slot,int slotId,int button,ContainerInput input,CallbackInfo ci){
    //$$     ddstweak$clearHandle(slot,input==ContainerInput.QUICK_MOVE,ci);
    //$$ }
    //#else
    @Inject(method="slotClicked",at=@At("HEAD"),cancellable=true)
    private void ddstweak$clearBulk(Slot slot,int slotId,int button,ClickType input,CallbackInfo ci){
        ddstweak$clearHandle(slot,input==ClickType.QUICK_MOVE,ci);
    }
    //#endif

    @Unique private void ddstweak$clearHandle(Slot slot,boolean quickMove,CallbackInfo ci){
        if(CreativeClearProtection.isEditing(ddstweak$clearScreen())){ci.cancel();return;}
        if(CreativeClearProtection.enabled()&&slot!=null&&slot==destroyItemSlot&&quickMove){
            ci.cancel();
            CreativeClearProtection.clear(ddstweak$clearScreen());
        }
    }

    @Unique private boolean ddstweak$editClick(double x,double y,int button){
        //#if MC >= 260300
        //$$ boolean left=button==InputConstants.MOUSE_BUTTON_LEFT;
        //#else
        boolean left=button==0;
        //#endif
        if(!CreativeClearProtection.editClick(ddstweak$clearScreen(),x,y,left))return false;
        ddstweak$clearConsumedButton=button;
        return true;
    }

    @Unique private boolean ddstweak$editRelease(int button){
        if(ddstweak$clearConsumedButton!=button)return false;
        ddstweak$clearConsumedButton=-1;return true;
    }

    @Unique private boolean ddstweak$editKey(int key){
        if(!CreativeClearProtection.isEditing(ddstweak$clearScreen()))return false;
        //#if MC >= 11700
        if(key==InputConstants.KEY_ESCAPE)CreativeClearProtection.finishEditing(ddstweak$clearScreen(),true);
        //#else
        //$$ if(key==256)CreativeClearProtection.finishEditing(ddstweak$clearScreen(),true);
        //#endif
        return true;
    }

    //#if MC >= 12109
    @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true)
    private void ddstweak$click(MouseButtonEvent event,boolean doubleClick,CallbackInfoReturnable<Boolean> cir){
        if(ddstweak$editClick(event.x(),event.y(),event.button()))cir.setReturnValue(true);
    }

    @Inject(method="mouseDragged",at=@At("HEAD"),cancellable=true)
    private void ddstweak$drag(MouseButtonEvent event,double dx,double dy,CallbackInfoReturnable<Boolean> cir){
        if(ddstweak$clearConsumedButton>=0||CreativeClearProtection.isEditing(ddstweak$clearScreen()))cir.setReturnValue(true);
    }

    @Inject(method="mouseReleased",at=@At("HEAD"),cancellable=true)
    private void ddstweak$release(MouseButtonEvent event,CallbackInfoReturnable<Boolean> cir){
        if(ddstweak$editRelease(event.button()))cir.setReturnValue(true);
    }

    @Inject(method="keyPressed",at=@At("HEAD"),cancellable=true)
    private void ddstweak$key(KeyEvent event,CallbackInfoReturnable<Boolean> cir){
        if(ddstweak$editKey(event.key()))cir.setReturnValue(true);
    }
    //#else
    //$$ @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true)
    //$$ private void ddstweak$click(double x,double y,int button,CallbackInfoReturnable<Boolean> cir){
    //$$     if(ddstweak$editClick(x,y,button))cir.setReturnValue(true);
    //$$ }
    //$$ @Inject(method="mouseDragged",at=@At("HEAD"),cancellable=true)
    //$$ private void ddstweak$drag(double x,double y,int button,double dx,double dy,CallbackInfoReturnable<Boolean> cir){
    //$$     if(ddstweak$clearConsumedButton>=0||CreativeClearProtection.isEditing(ddstweak$clearScreen()))cir.setReturnValue(true);
    //$$ }
    //$$ @Inject(method="mouseReleased",at=@At("HEAD"),cancellable=true)
    //$$ private void ddstweak$release(double x,double y,int button,CallbackInfoReturnable<Boolean> cir){
    //$$     if(ddstweak$editRelease(button))cir.setReturnValue(true);
    //$$ }
    //$$ @Inject(method="keyPressed",at=@At("HEAD"),cancellable=true)
    //$$ private void ddstweak$key(int key,int scan,int modifiers,CallbackInfoReturnable<Boolean> cir){
    //$$     if(ddstweak$editKey(key))cir.setReturnValue(true);
    //$$ }
    //#endif

    //#if MC >= 12002
    @Inject(method="mouseScrolled",at=@At("HEAD"),cancellable=true)
    private void ddstweak$scroll(double x,double y,double horizontal,double vertical,CallbackInfoReturnable<Boolean> cir){
        if(CreativeClearProtection.isEditing(ddstweak$clearScreen()))cir.setReturnValue(true);
    }
    //#else
    //$$ @Inject(method="mouseScrolled",at=@At("HEAD"),cancellable=true)
    //$$ private void ddstweak$scroll(double x,double y,double vertical,CallbackInfoReturnable<Boolean> cir){
    //$$     if(CreativeClearProtection.isEditing(ddstweak$clearScreen()))cir.setReturnValue(true);
    //$$ }
    //#endif

    /**
     * Screen-local status stays above the inventory dimming layer, not in the HUD actionbar.
     * 界面内提示在背包遮罩之上，不再借用 HUD Actionbar。
     */
    //#if MC >= 260400
    //$$ @Inject(method="extractRenderState",at=@At("TAIL"))
    //$$ private void ddstweak$drawStatus(GuiGraphicsExtractor graphics,CallbackInfo ci){
    //#elseif MC >= 260100
    //$$ @Inject(method="extractRenderState",at=@At("TAIL"))
    //$$ private void ddstweak$drawStatus(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float partialTick,CallbackInfo ci){
    //#elseif MC >= 12000
    @Inject(method="render",at=@At("TAIL"))
    private void ddstweak$drawStatus(GuiGraphics graphics,int mouseX,int mouseY,float partialTick,CallbackInfo ci){
    //#elseif MC >= 11600
    //$$ @Inject(method="render",at=@At("TAIL"))
    //$$ private void ddstweak$drawStatus(PoseStack graphics,int mouseX,int mouseY,float partialTick,CallbackInfo ci){
    //#else
    //$$ @Inject(method="render",at=@At("TAIL"))
    //$$ private void ddstweak$drawStatus(int mouseX,int mouseY,float partialTick,CallbackInfo ci){
    //$$     Object graphics=null;
    //#endif
        CreativeModeInventoryScreen screen=ddstweak$clearScreen();
        String status=CreativeClearProtection.status(screen);
        if(status==null)return;
        AbstractContainerScreenAccessor bounds=(AbstractContainerScreenAccessor)(Object)screen;
        Font font=Minecraft.getInstance().font;
        //#if MC >= 12000
        var label=MinecraftCompat.translatable("dds-tweak.creative_clear."+status);
        var text="editing".equals(status)?MouseButtonHint.LEFT.label(label):label;
        int textWidth=font.width(text);
        //#else
        //$$ String label=MinecraftCompat.translatable("dds-tweak.creative_clear."+status).getString();
        //$$ int textWidth=font.width(label);
        //#endif
        int x=Math.max(4,Math.min(screen.width-textWidth-4,
                bounds.ddstweak$clearLeftPos()+(bounds.ddstweak$clearImageWidth()-textWidth)/2));
        int y=bounds.ddstweak$clearTopPos()+bounds.ddstweak$clearImageHeight()+30;
        if(y+12>screen.height)y=Math.max(4,bounds.ddstweak$clearTopPos()-43);
        ScreenRenderCompat.fill(graphics,x-3,y-2,x+textWidth+3,y+11,0xB0202020);
        //#if MC >= 260100
        //$$ graphics.text(font,text,x,y,0xFFFFFFFF,true);
        //#elseif MC >= 12000
        graphics.drawString(font,text,x,y,0xFFFFFFFF,true);
        //#else
        //$$ ScreenRenderCompat.text(graphics,font,label,x,y,0xFFFFFFFF,true);
        //#endif
    }

    @Inject(method={"selectTab","removed"},at=@At("HEAD"))
    private void ddstweak$finishEdit(CallbackInfo ci){
        CreativeClearProtection.finishEditing(ddstweak$clearScreen(),false);
        ddstweak$clearConsumedButton=-1;
    }
}
