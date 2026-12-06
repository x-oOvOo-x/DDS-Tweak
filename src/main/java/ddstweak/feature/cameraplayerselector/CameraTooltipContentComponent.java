package ddstweak.feature.cameraplayerselector;

//#if MC >= 12106
import ddstweak.platform.minecraft.ScreenRenderCompat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
//#if MC >= 260100
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a complete Camera tooltip as one native tooltip component, preserving vanilla placement.
 * 通过原版 Tooltip 组件绘制 Camera 提示内容，并保留原版定位。
 */
final class CameraTooltipContentComponent implements ClientTooltipComponent {
    static final float DESCRIPTION_SCALE=0.90F,COMMAND_SCALE=0.85F;
    static final int COMMAND_PADDING_X=3,COMMAND_PADDING_Y=1;
    static final int COMMAND_BACKGROUND=0x88404040,DIVIDER_COLOR=CameraTooltipDivider.DIVIDER_COLOR;
    private static final int DIVIDER_HEIGHT=5,SPACER_HEIGHT=3;
    private static final int BODY_CONTENT_OFFSET_Y=1,COMMAND_TEXT_EXTRA_OFFSET_Y=1;
    static final int SINGLE_COMPONENT_HEIGHT_COMPENSATION=2,VANILLA_TOOLTIP_BOTTOM_PADDING=3;

    private final List<Row> rows;
    private final int width,height;

    CameraTooltipContentComponent(List<CameraTooltipLine> lines,Font font){
        rows=new ArrayList<>(lines.size()+1);
        int contentWidth=0,bodyTextWidth=0,totalHeight=0;
        boolean skipInitialSpacer=lines.size()>1&&lines.get(0).kind==CameraTooltipLine.Kind.TITLE
                &&lines.get(1).kind==CameraTooltipLine.Kind.SPACER;
        for(int i=0;i<lines.size();i++){
            CameraTooltipLine line=lines.get(i);
            if(skipInitialSpacer&&i==1)continue;
            if(line.kind==CameraTooltipLine.Kind.SPACER){
                rows.add(Row.spacer());
                totalHeight+=SPACER_HEIGHT;
                continue;
            }
            ClientTooltipComponent text=ClientTooltipComponent.create(line.component.getVisualOrderText());
            float scale=scaleFor(line.kind);
            int textWidth=scaledWidth(text.getWidth(font),scale);
            int rowWidth=line.kind==CameraTooltipLine.Kind.COMMAND?commandWidth(textWidth):textWidth;
            int textHeight=componentHeight(text,font);
            int scaledTextHeight=scaledHeight(textHeight,scale);
            int rowHeight=line.kind==CameraTooltipLine.Kind.COMMAND?commandHeight(scaledTextHeight):textHeight;
            Row row=new Row(line.kind,text,scale,rowWidth,rowHeight);
            rows.add(row);
            contentWidth=Math.max(contentWidth,rowWidth);
            if(line.kind!=CameraTooltipLine.Kind.TITLE)bodyTextWidth=Math.max(bodyTextWidth,textWidth);
            totalHeight+=rowHeight;
        }
        if(rows.size()>1&&rows.get(0).kind==CameraTooltipLine.Kind.TITLE&&bodyTextWidth>0){
            rows.add(1,Row.divider(bodyTextWidth));
            totalHeight+=DIVIDER_HEIGHT;
        }
        width=contentWidth;
        height=tooltipHeight(totalHeight);
    }

    static int scaledWidth(int width,float scale){return Math.max(0,(int)Math.ceil(width*scale));}
    static int scaledHeight(int height,float scale){return Math.max(0,(int)Math.ceil(height*scale));}
    static int commandWidth(int scaledTextWidth){return scaledTextWidth+COMMAND_PADDING_X*2;}
    static int commandHeight(int scaledTextHeight){return scaledTextHeight+COMMAND_PADDING_Y*2;}
    static int commandTextOffsetY(int rowHeight,int scaledTextHeight){
        return Math.max(0,(rowHeight-scaledTextHeight)/2)+COMMAND_TEXT_EXTRA_OFFSET_Y;
    }
    static int tooltipHeight(int contentHeight){
        // Vanilla subtracts 2 px when laying out a single tooltip component.
        return contentHeight+SINGLE_COMPONENT_HEIGHT_COMPENSATION;
    }
    static float scaleFor(CameraTooltipLine.Kind kind){
        return kind==CameraTooltipLine.Kind.TITLE?1.0F
                :kind==CameraTooltipLine.Kind.COMMAND?COMMAND_SCALE:DESCRIPTION_SCALE;
    }

    private static int componentHeight(ClientTooltipComponent component,Font font){
        return component.getHeight(font);
    }

    @Override public int getWidth(Font font){return width;}
    @Override public int getHeight(Font font){return height;}

    //#if MC >= 260100
    //$$ @Override public void extractImage(Font font,int x,int y,int w,int h,GuiGraphicsExtractor graphics){drawImages(graphics,x,y);}
    //$$ @Override public void extractText(GuiGraphicsExtractor graphics,Font font,int x,int y){drawText(graphics,font,x,y);}
    //#else
    @Override public void renderImage(Font font,int x,int y,int w,int h,GuiGraphics graphics){drawImages(graphics,x,y);}
    @Override public void renderText(GuiGraphics graphics,Font font,int x,int y){drawText(graphics,font,x,y);}
    //#endif

    private void drawImages(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor graphics,
            //#else
            GuiGraphics graphics,
            //#endif
            int x,int y){
        int rowY=y;
        for(Row row:rows){
            if(row.kind==CameraTooltipLine.Kind.SPACER){
                rowY+=row.height;
                continue;
            }
            if(row.kind==CameraTooltipLine.Kind.DIVIDER){
                ScreenRenderCompat.fill(graphics,x,rowY+2,x+row.width,rowY+3,DIVIDER_COLOR);
            }else if(row.kind==CameraTooltipLine.Kind.COMMAND){
                ScreenRenderCompat.fill(graphics,x,rowY,x+row.width,rowY+row.height,COMMAND_BACKGROUND);
            }
            rowY+=row.height;
            if(row.kind==CameraTooltipLine.Kind.DIVIDER)rowY+=BODY_CONTENT_OFFSET_Y;
        }
    }

    private void drawText(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor graphics,
            //#else
            GuiGraphics graphics,
            //#endif
            Font font,int x,int y){
        int rowY=y;
        for(Row row:rows){
            if(row.text==null){
                rowY+=row.height;
                if(row.kind==CameraTooltipLine.Kind.DIVIDER)rowY+=BODY_CONTENT_OFFSET_Y;
                continue;
            }
            int textX=x+(row.kind==CameraTooltipLine.Kind.COMMAND?COMMAND_PADDING_X:0);
            int scaledTextHeight=scaledHeight(componentHeight(row.text,font),row.scale);
            int textY=rowY+(row.kind==CameraTooltipLine.Kind.COMMAND
                    ?commandTextOffsetY(row.height,scaledTextHeight):0);
            if(row.scale==1.0F)drawText(row.text,graphics,font,textX,textY);
            else{
                graphics.pose().pushMatrix();
                try{
                    graphics.pose().translate((float)textX,(float)textY);
                    graphics.pose().scale(row.scale,row.scale);
                    drawText(row.text,graphics,font,0,0);
                }finally{graphics.pose().popMatrix();}
            }
            rowY+=row.height;
        }
    }

    private static void drawText(ClientTooltipComponent component,
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor graphics,
            //#else
            GuiGraphics graphics,
            //#endif
            Font font,int x,int y){
        //#if MC >= 260100
        //$$ component.extractText(graphics,font,x,y);
        //#else
        component.renderText(graphics,font,x,y);
        //#endif
    }

    private static final class Row {
        final CameraTooltipLine.Kind kind;
        final ClientTooltipComponent text;
        final float scale;
        final int width,height;

        Row(CameraTooltipLine.Kind kind,ClientTooltipComponent text,float scale,int width,int height){
            this.kind=kind;this.text=text;this.scale=scale;this.width=width;this.height=height;
        }
        static Row spacer(){return new Row(CameraTooltipLine.Kind.SPACER,null,1.0F,0,SPACER_HEIGHT);}
        static Row divider(int width){return new Row(CameraTooltipLine.Kind.DIVIDER,null,1.0F,width,DIVIDER_HEIGHT);}
    }
}
//#endif
