package ddstweak.feature.carpetrules;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import java.util.List;
//#if MC >= 260100
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//#elseif MC >= 12000
import net.minecraft.client.gui.GuiGraphics;
//#endif
//#if MC >= 12106
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import java.util.ArrayList;
//#endif

/** Use Minecraft's own tooltip layout and resource-pack sprites inside the scaled canvas. */
public final class CarpetRuleNativeTooltip {
    private CarpetRuleNativeTooltip(){}

    //#if MC >= 260100
    //$$ public static void draw(GuiGraphicsExtractor g,Font font,List<Component> lines,
    //$$                  int mx,int my,int width,int height){
    //$$     if(lines.isEmpty())return;
    //$$     List<ClientTooltipComponent> components=new ArrayList<>();
    //$$     for(Component line:lines)components.add(ClientTooltipComponent.create(line.getVisualOrderText()));
    //$$     g.nextStratum();
    //$$     g.tooltip(font,components,mx,my,
    //$$             (screenWidth,screenHeight,x,y,w,h)->
    //$$                     DefaultTooltipPositioner.INSTANCE.positionTooltip(width,height,x,y,w,h),
    //#if MC >= 260400
    //$$             null,0);
    //#elseif MC >= 260300
    //$$             null,false);
    //#else
    //$$             null);
    //#endif
    //$$ }
    //#elseif MC >= 12106
    public static void draw(GuiGraphics g,Font font,List<Component> lines,
                     int mx,int my,int width,int height){
        if(lines.isEmpty())return;
        List<ClientTooltipComponent> components=new ArrayList<>();
        for(Component line:lines)components.add(ClientTooltipComponent.create(line.getVisualOrderText()));
        g.nextStratum();
        g.renderTooltip(font,components,mx,my,
                (screenWidth,screenHeight,x,y,w,h)->
                        DefaultTooltipPositioner.INSTANCE.positionTooltip(width,height,x,y,w,h),
                null);
    }
    //#elseif MC >= 12000
    //$$ public static void draw(GuiGraphics g,Font font,List<Component> lines,
    //$$                  int mx,int my,int width,int height){
    //$$     if(!lines.isEmpty())g.renderComponentTooltip(font,lines,mx,my);
    //$$ }
    //#endif
}
