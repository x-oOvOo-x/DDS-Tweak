package ddstweak.feature.cameraplayerselector;

//#if MC >= 11800 && MC < 12106
//$$ import ddstweak.platform.minecraft.ScreenRenderCompat;
//$$ import net.minecraft.client.gui.Font;
//$$ import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
//$$ import net.minecraft.world.inventory.tooltip.TooltipComponent;
//$$ import net.fabricmc.fabric.api.client.rendering.v1.TooltipComponentCallback;
//#if MC >= 12000
//$$ import net.minecraft.client.gui.GuiGraphics;
//#else
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//$$ import net.minecraft.client.renderer.entity.ItemRenderer;
//#endif

//$$ /**
 //$$ * A one-pixel drawn divider inserted by the vanilla tooltip component pipeline.
 //$$ * 通过原版 Tooltip 组件插入一像素绘制横线，不增加整行文字高度。
 //$$ */
//$$ final class CameraTooltipRuleComponent implements ClientTooltipComponent, TooltipComponent {
    //$$ static final int COLOR=CameraTooltipDivider.DIVIDER_COLOR;
    //$$ private final int width;

    //$$ CameraTooltipRuleComponent(int width){this.width=Math.max(0,width);}

    //$$ static void register(){
        //$$ TooltipComponentCallback.EVENT.register(data ->
                //$$ data instanceof CameraTooltipRuleComponent?(CameraTooltipRuleComponent)data:null);
    //$$ }

    //#if MC >= 12102
    //$$ @Override public int getHeight(Font font){return 1;}
    //#else
    //$$ @Override public int getHeight(){return 1;}
    //#endif
    //$$ @Override public int getWidth(Font font){return width;}

    //#if MC >= 12102
    //$$ @Override public void renderImage(Font font,int x,int y,int componentWidth,int componentHeight,GuiGraphics graphics){
        //$$ graphics.fill(x,y,x+Math.min(width,componentWidth),y+1,COLOR);
    //$$ }
    //#elseif MC >= 12000
    //$$ @Override public void renderImage(Font font,int x,int y,GuiGraphics graphics){
        //$$ graphics.fill(x,y,x+width,y+1,COLOR);
    //$$ }
    //#elseif MC >= 11900
    //$$ @Override public void renderImage(Font font,int x,int y,PoseStack poseStack,ItemRenderer itemRenderer){
        //$$ ScreenRenderCompat.fill(poseStack,x,y,x+width,y+1,COLOR);
    //$$ }
    //#elseif MC >= 11800
    //$$ @Override public void renderImage(Font font,int x,int y,PoseStack poseStack,ItemRenderer itemRenderer,int zIndex){
        //$$ poseStack.pushPose();
        //$$ try{
            //$$ poseStack.translate(0.0D,0.0D,zIndex);
            //$$ ScreenRenderCompat.fill(poseStack,x,y,x+width,y+1,COLOR);
        //$$ }finally{
            //$$ poseStack.popPose();
        //$$ }
    //$$ }
    //#endif
//$$ }
//#endif
