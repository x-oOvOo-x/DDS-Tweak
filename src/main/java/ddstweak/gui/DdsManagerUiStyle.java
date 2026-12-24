package ddstweak.gui;

import ddstweak.platform.minecraft.ScreenRenderCompat;
import net.minecraft.client.gui.Font;
//#if MC >= 260100
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
//#if MC >= 12000
import net.minecraft.client.gui.GuiGraphics;
//#else
//#if MC >= 11600
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif
//#endif
//#endif

/** Shared visual primitives for DT managers. No rule or material business state. */
public class DdsManagerUiStyle {
    public static final int ACCENT=0xFF68C993;
    public static final int CHECKBOX_SIZE=9;
    public static final int SELECTION_BACKING_SHIFT=2,TAB_BACKING_SHIFT=1;
    public static final int SELECTED=DdsUiPalette.SELECTED,HOVER=DdsUiPalette.HOVER,ROW=DdsUiPalette.ROW;
    protected DdsManagerUiStyle(){}
    public static void rounded(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor g,
            //#elseif MC >= 12000
            GuiGraphics g,
            //#elseif MC >= 11600
            //$$ PoseStack g,
            //#else
            //$$ Object g,
            //#endif
            int x1,int y1,int x2,int y2,float radius,int color){
        if(x2<=x1||y2<=y1)return;
        float r=Math.max(0,Math.min(radius,Math.min(x2-x1,y2-y1)/2.0f));
        SdfRoundedRectRenderer.fill(g,x1,y1,x2,y2,r,color);
    }

    public static void selectedAccent(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor g,
            //#elseif MC >= 12000
            GuiGraphics g,
            //#elseif MC >= 11600
            //$$ PoseStack g,
            //#else
            //$$ Object g,
            //#endif
            int left,int top,int right,int height,float radius,int shift){
        if(shift<=0||height<=0||right<=left)return;
        //#if MC >= 260100
        //$$ // Subtract both SDF masks; the curved accent extends inside left.
        //$$ SdfRoundedRectRenderer.leftAccent(g,left,top,right,top+height,radius,shift,ACCENT);
        //#else
        int bottom=top+height;
        for(int y=top;y<bottom;y++){
            for(int x=left-shift;x<Math.min(right-shift,left+radius);x++){
                int backing=roundedCoverage(x,y,left-shift,top,right-shift,bottom,radius);
                int front=roundedCoverage(x,y,left,top,right,bottom,radius);
                int visible=Math.max(0,backing-front);
                if(visible>0){
                    int alpha=(255*visible+8)/16;
                    ScreenRenderCompat.fill(g,x,y,x+1,y+1,(alpha<<24)|(ACCENT&0xFFFFFF));
                }
            }
        }
        //#endif
    }

    public static int roundedCoverage(int x,int y,int left,int top,int right,int bottom,float radius){
        if(x<left||x>=right||y<top||y>=bottom)return 0;
        float r=Math.max(0,Math.min(radius,Math.min(right-left,bottom-top)/2.0f));
        if(r==0)return 16;
        int px=Math.min(x-left,right-1-x),py=Math.min(y-top,bottom-1-y);
        return px>=r||py>=r?16:cornerCoverage(r,px,py);
    }

    public static void ruleCardBackground(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor g,
            //#elseif MC >= 12000
            GuiGraphics g,
            //#elseif MC >= 11600
            //$$ PoseStack g,
            //#else
            //$$ Object g,
            //#endif
            int left,int top,int right,int height,boolean selected,boolean hovered){
        float radius=selected?7.5f:7.0f;
        if(selected)selectedAccent(g,left,top,right,height,radius,SELECTION_BACKING_SHIFT);
        rounded(g,left,top,right,top+height,radius,
                selected?SELECTED:hovered?HOVER:ROW);
    }

    public static void tabBackground(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor g,
            //#elseif MC >= 12000
            GuiGraphics g,
            //#elseif MC >= 11600
            //$$ PoseStack g,
            //#else
            //$$ Object g,
            //#endif
            int left,int top,int right,int height,int radius,
            boolean selected,boolean hovered,int idleColor){
        if(selected)selectedAccent(g,left,top,right,height,radius,TAB_BACKING_SHIFT);
        rounded(g,left,top,right,top+height,radius,
                selected?SELECTED:hovered?HOVER:idleColor);
    }

    public static int visualTextY(int top,int height,int lineHeight){
        return top+(height-lineHeight)/2+1;
    }

    public static void toolbarButton(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor g,
            //#elseif MC >= 12000
            GuiGraphics g,
            //#elseif MC >= 11600
            //$$ PoseStack g,
            //#else
            //$$ Object g,
            //#endif
            Font font,String label,int x,int y,int width,int height,
            boolean hovered,boolean active,boolean selected){
        rounded(g,x,y,x+width,y+height,5,
                !active?0xFF30363C:selected?0xFF2E7358:hovered?0xFF426557:0xFF343D43);
        int color=active?0xFFF0F5F3:0xFF8B969B;
        String shown=fit(font,label,width-10);
        ScreenRenderCompat.text(g,font,shown,x+(width-font.width(shown))/2,
                visualTextY(y,height,font.lineHeight),color,true);
    }

    public static void drawToggle(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor g,
            //#elseif MC >= 12000
            GuiGraphics g,
            //#elseif MC >= 11600
            //$$ PoseStack g,
            //#else
            //$$ Object g,
            //#endif
            int x,int y,int w,int h,boolean enabled,boolean pending,boolean hover){
        rounded(g,x,y,x+w,y+h,h/2,DdsUiPalette.toggleTrack(enabled,hover));
        int knob=enabled?x+w-h+2:x+2;
        rounded(g,knob,y+2,knob+h-4,y+h-2,h/2,0xFFF4F5F6);
        if(pending)ScreenRenderCompat.fill(g,x+w-2,y-2,x+w+2,y+2,0xFFFFD27C);
    }

    /** Reusable 11px hit-area checkbox shared by DT multi-select controls. */
    public static void drawCheckbox(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor g,
            //#elseif MC >= 12000
            GuiGraphics g,
            //#elseif MC >= 11600
            //$$ PoseStack g,
            //#else
            //$$ Object g,
            //#endif
            int x,int y,boolean checked){
        int inset=(11-CHECKBOX_SIZE)/2;
        ScreenRenderCompat.fill(g,x+inset,y+inset,
                x+inset+CHECKBOX_SIZE,y+inset+CHECKBOX_SIZE,0xFF9FAFB2);
        ScreenRenderCompat.fill(g,x+inset+1,y+inset+1,
                x+inset+CHECKBOX_SIZE-1,y+inset+CHECKBOX_SIZE-1,0xFF282E33);
        if(checked)ScreenRenderCompat.fill(g,x+inset+2,y+inset+2,
                x+inset+CHECKBOX_SIZE-2,y+inset+CHECKBOX_SIZE-2,0xFFE6FFF1);
    }

    public static void dropdownArrow(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor g,
            //#elseif MC >= 12000
            GuiGraphics g,
            //#elseif MC >= 11600
            //$$ PoseStack g,
            //#else
            //$$ Object g,
            //#endif
            int x,int y,int color){
        //#if MC >= 260100
        //$$ SdfRoundedRectRenderer.triangle(g,x,y,x+8,y+4,false,color);
        //#else
        ScreenRenderCompat.fill(g,x,y,x+8,y+1,color);
        ScreenRenderCompat.fill(g,x+1,y+1,x+7,y+2,color);
        ScreenRenderCompat.fill(g,x+2,y+2,x+6,y+3,color);
        ScreenRenderCompat.fill(g,x+3,y+3,x+5,y+4,color);
        //#endif
    }

    /** Match the dropdown arrow's pixel shape for collapsible sidebar headings. */
    public static void disclosureArrow(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor g,
            //#elseif MC >= 12000
            GuiGraphics g,
            //#elseif MC >= 11600
            //$$ PoseStack g,
            //#else
            //$$ Object g,
            //#endif
            int x,int y,boolean expanded,int color){
        if(expanded){
            dropdownArrow(g,x,y+1,color);
            return;
        }
        //#if MC >= 260100
        //$$ SdfRoundedRectRenderer.triangle(g,x+1,y,x+5,y+8,true,color);
        //#else
        // Match the established 8x4 pixel arrow on pre-26.x.
        ScreenRenderCompat.fill(g,x+1,y,x+2,y+8,color);
        ScreenRenderCompat.fill(g,x+2,y+1,x+3,y+7,color);
        ScreenRenderCompat.fill(g,x+3,y+2,x+4,y+6,color);
        ScreenRenderCompat.fill(g,x+4,y+3,x+5,y+5,color);
        //#endif
    }

    /** Draw a centered 12x12 icon independently of font metrics. */
    public static void glyph(
            //#if MC >= 260100
            //$$ GuiGraphicsExtractor g,
            //#elseif MC >= 12000
            GuiGraphics g,
            //#elseif MC >= 11600
            //$$ PoseStack g,
            //#else
            //$$ Object g,
            //#endif
            String kind,int x,int y,int color){
        if("plus".equals(kind)){
            ScreenRenderCompat.fill(g,x+2,y+5,x+10,y+7,color);
            ScreenRenderCompat.fill(g,x+5,y+2,x+7,y+10,color);
        }else if("menu".equals(kind)){
            ScreenRenderCompat.fill(g,x+1,y+2,x+11,y+4,color);
            ScreenRenderCompat.fill(g,x+1,y+5,x+11,y+7,color);
            ScreenRenderCompat.fill(g,x+1,y+8,x+11,y+10,color);
        }else if("trash".equals(kind)){
            ScreenRenderCompat.fill(g,x+2,y+3,x+10,y+4,color);
            ScreenRenderCompat.fill(g,x+4,y+2,x+8,y+3,color);
            ScreenRenderCompat.fill(g,x+3,y+4,x+4,y+10,color);
            ScreenRenderCompat.fill(g,x+8,y+4,x+9,y+10,color);
            ScreenRenderCompat.fill(g,x+4,y+10,x+8,y+11,color);
            ScreenRenderCompat.fill(g,x+5,y+5,x+6,y+9,color);
            ScreenRenderCompat.fill(g,x+7,y+5,x+8,y+9,color);
        }else if("remove".equals(kind)){
            for(int i=0;i<7;i++){
                ScreenRenderCompat.fill(g,x+2+i,y+2+i,x+4+i,y+4+i,color);
                ScreenRenderCompat.fill(g,x+8-i,y+2+i,x+10-i,y+4+i,color);
            }
        }
    }

    private static String fit(Font font,String value,int width){
        if(value==null||width<=0)return "";
        if(font.width(value)<=width)return value;
        int n=value.length();
        while(n>0&&font.width(value.substring(0,n)+"…")>width)n--;
        return value.substring(0,n)+"…";
    }

    private static int cornerCoverage(float radius,int pixelX,int pixelY){
        int hits=0;
        for(int sy=0;sy<4;sy++)for(int sx=0;sx<4;sx++){
            double x=radius-pixelX-(sx+0.5)/4.0;
            double y=radius-pixelY-(sy+0.5)/4.0;
            if(x*x+y*y<=radius*radius)hits++;
        }
        return hits;
    }
}
