package ddstweak.feature.cameraplayerselector;

import ddstweak.gui.tooltip.TooltipLine;

import net.minecraft.network.chat.Component;
//#if MC < 11600
//$$ import net.minecraft.ChatFormatting;
//#elseif MC >= 11600
import net.minecraft.network.chat.TextColor;
//#endif
//#if MC >= 11600 && MC < 11800
//$$ import ddstweak.platform.minecraft.ScreenRenderCompat;
//$$ import net.minecraft.client.gui.Font;
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** Styling helpers and version-aware geometry for the native Camera tooltip. */
final class CameraTooltipDivider {
    static final int DIVIDER_COLOR=0xFF777777;
    static final int LEGACY_RULE_Y_OFFSET=9;

    private CameraTooltipDivider(){}

    static Component shortcut(Component line){
        //#if MC >= 11600
        return line.copy().withStyle(style->style.withColor(TextColor.fromRgb(0xFFE29A)));
        //#else
        //$$ return line.copy().withStyle(ChatFormatting.YELLOW);
        //#endif
    }

    static List<Component> legacyComponents(List<TooltipLine> lines){
        List<Component> result=new ArrayList<>(lines.size());
        for(TooltipLine line:lines)
            if(line.kind!=TooltipLine.Kind.SPACER)result.add(line.component);
        return result;
    }

    static int bodyWidth(List<Component> lines,ToIntFunction<String> measure){
        int width=0;
        for(int i=1;i<lines.size();i++)
            width=Math.max(width,measure.applyAsInt(lines.get(i).getString()));
        return width;
    }

    static int tooltipTextWidth(List<Component> lines,ToIntFunction<String> measure){
        int width=0;
        for(Component line:lines)width=Math.max(width,measure.applyAsInt(line.getString()));
        return width;
    }

    static int legacyTooltipHeight(int lineCount){
        return lineCount<=1?8:10*lineCount;
    }

    static int legacyTooltipX(int mouseX,int tooltipWidth,int screenWidth){
        int x=mouseX+12;
        return x+tooltipWidth>screenWidth?x-28-tooltipWidth:x;
    }

    static int legacyTooltipY(int mouseY,int tooltipHeight,int screenHeight){
        int y=mouseY-12;
        return y+tooltipHeight+6>screenHeight?screenHeight-tooltipHeight-6:y;
    }

    //#if MC >= 11600 && MC < 11800
    //$$ static void drawLegacyRule(PoseStack graphics,Font font,List<Component> lines,
            //$$ int mouseX,int mouseY,int screenWidth,int screenHeight){
        //$$ int ruleWidth=bodyWidth(lines,font::width);
        //$$ if(ruleWidth<=0)return;

        //$$ int tooltipWidth=tooltipTextWidth(lines,font::width);
        //$$ int tooltipHeight=legacyTooltipHeight(lines.size());
        //$$ int tooltipX=legacyTooltipX(mouseX,tooltipWidth,screenWidth);
        //$$ int tooltipY=legacyTooltipY(mouseY,tooltipHeight,screenHeight);

        //$$ graphics.pushPose();
        //$$ try{
            //$$ graphics.translate(0.0D,0.0D,400.0D);
            //$$ int ruleY=tooltipY+LEGACY_RULE_Y_OFFSET;
            //$$ ScreenRenderCompat.fill(graphics,tooltipX,ruleY,tooltipX+ruleWidth,ruleY+1,DIVIDER_COLOR);
        //$$ }finally{
            //$$ graphics.popPose();
        //$$ }
    //$$ }
    //#endif
}
