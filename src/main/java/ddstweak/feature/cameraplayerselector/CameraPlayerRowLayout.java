package ddstweak.feature.cameraplayerselector;

import java.util.function.ToIntFunction;

/**
 * Shared geometry and name fitting for the scrolling avatar rows.
 * 玩家头像滚动行的布局与名称裁剪计算。
 */
final class CameraPlayerRowLayout {
    static final int SLOT=22,GAP=3,PEEK=6,MAX_PLAYERS=9;
    private static final int LABEL_GAP=6,SCREEN_MARGIN=8;
    private CameraPlayerRowLayout(){}

    static int rowWidth(int count){return count<=0?0:count*(SLOT+GAP)-GAP;}

    static int panelLeft(int screenWidth,int labelWidth,int desired){
        int original=Math.max(SCREEN_MARGIN,(screenWidth-360)/2);
        int rowLeft=(screenWidth-rowWidth(desired))/2;
        return Math.max(SCREEN_MARGIN,Math.min(original,rowLeft-labelWidth-LABEL_GAP-GAP-PEEK));
    }

    static int capacity(int screenWidth,int panelLeft,int labelWidth,int desired){
        int usable=screenWidth-2*(panelLeft+labelWidth+LABEL_GAP+GAP+PEEK);
        return Math.max(1,Math.min(Math.min(MAX_PLAYERS,desired),(usable+GAP)/(SLOT+GAP)));
    }

    static String fitName(String name,int maxWidth,ToIntFunction<String> width){
        if(width.applyAsInt(name)<=maxWidth)return name;
        String suffix="…";
        if(width.applyAsInt(suffix)>maxWidth)return "";
        int end=name.length();
        do{
            end=name.offsetByCodePoints(end,-1);
        }while(end>0&&width.applyAsInt(name.substring(0,end)+suffix)>maxWidth);
        return name.substring(0,end)+suffix;
    }
}
