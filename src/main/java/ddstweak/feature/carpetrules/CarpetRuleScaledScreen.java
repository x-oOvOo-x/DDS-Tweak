package ddstweak.feature.carpetrules;

import ddstweak.platform.minecraft.ScreenRenderCompat;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
//#if MC >= 260100
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//#elseif MC >= 12000
import net.minecraft.client.gui.GuiGraphics;
//#elseif MC >= 11600
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif
//#if MC >= 12109
import net.minecraft.client.input.MouseButtonEvent;
//#endif

/**
 * Fixed 960x540 logical canvas for the three Carpet screens.
 * Only these screens opt in; the Minecraft GUI scale is never changed.
 */
public abstract class CarpetRuleScaledScreen extends Screen {
    private CarpetRuleCanvas canvas=CarpetRuleCanvas.fit(960,540);
    private int windowGuiWidth=CarpetRuleCanvas.WIDTH;
    private int windowGuiHeight=CarpetRuleCanvas.HEIGHT;

    protected CarpetRuleScaledScreen(Component title){super(title);}

    /** Must run before creating widgets in each screen's init(). */
    protected final void initRuleCanvas(){
        windowGuiWidth=width;
        windowGuiHeight=height;
        canvas=CarpetRuleCanvas.fit(windowGuiWidth,windowGuiHeight);
        width=CarpetRuleCanvas.WIDTH;
        height=CarpetRuleCanvas.HEIGHT;
    }

    protected final int virtualMouseX(int x){return (int)Math.floor(virtualMouseX((double)x));}
    protected final int virtualMouseY(int y){return (int)Math.floor(virtualMouseY((double)y));}
    protected final double virtualMouseX(double x){return canvas.x(x);}
    protected final double virtualMouseY(double y){return canvas.y(y);}

    //#if MC >= 12109
    protected final MouseButtonEvent virtualMouse(MouseButtonEvent event){
        return new MouseButtonEvent(virtualMouseX(event.x()),
                virtualMouseY(event.y()),event.buttonInfo());
    }

    @Override public boolean mouseReleased(MouseButtonEvent event){
        return super.mouseReleased(virtualMouse(event));
    }

    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy){
        return super.mouseDragged(virtualMouse(event),dx/canvas.scale(),dy/canvas.scale());
    }
    //#else
    //$$ @Override public boolean mouseReleased(double x,double y,int button){
    //$$     return super.mouseReleased(virtualMouseX(x),virtualMouseY(y),button);
    //$$ }
    //$$ @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
    //$$     return super.mouseDragged(virtualMouseX(x),virtualMouseY(y),button,
    //$$             dx/canvas.scale(),dy/canvas.scale());
    //$$ }
    //#endif

    @Override public void mouseMoved(double x,double y){
        super.mouseMoved(virtualMouseX(x),virtualMouseY(y));
    }

    protected final void renderRuleCanvas(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor graphics,
            //#elseif MC >= 12000
            GuiGraphics graphics,
            //#elseif MC >= 11600
            //$$ PoseStack graphics,
            //#else
            //$$ Object graphics,
            //#endif
            Runnable body){
        // Fill the whole *window* before entering the reduced virtual canvas.
        // Letterbox space must receive the same translucent mask as the panels.
        ScreenRenderCompat.fill(graphics,0,0,windowGuiWidth,windowGuiHeight,0xB0000000);
        ScreenRenderCompat.transformedGui(graphics,
                (float)canvas.left(),(float)canvas.top(),(float)canvas.scale(),body);
    }
}
