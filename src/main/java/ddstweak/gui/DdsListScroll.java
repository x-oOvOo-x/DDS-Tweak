package ddstweak.gui;

/** Shared list geometry; render, pointer and scrollbar consume the same position. */
public final class DdsListScroll {
    private final int cardHeight,gap,stride;
    public DdsListScroll(int cardHeight,int gap){
        if(cardHeight<=0||gap<0)throw new IllegalArgumentException("Invalid list geometry");
        this.cardHeight=cardHeight;this.gap=gap;this.stride=cardHeight+gap;
    }
    private double position,target;

    public void reset(){position=0;target=0;}
    public double position(){return position;}
    public int top(int viewportTop,int index){return viewportTop+(int)Math.round(index*stride-position);}

    public void wheel(double amount,int count,int viewportHeight){
        target=clamp(target-amount*stride*1.6,0,max(count,viewportHeight));
    }

    public void scrollToFraction(double fraction,int count,int viewportHeight){
        target=clamp(fraction,0,1)*max(count,viewportHeight);
        position=target;
    }

    public int thumbHeight(int count,int viewportHeight,int trackHeight){
        return thumbHeightFor(count,viewportHeight,trackHeight,cardHeight,gap);
    }

    public int thumbTop(int trackTop,int count,int viewportHeight,int trackHeight){
        int travel=Math.max(0,trackHeight-thumbHeight(count,viewportHeight,trackHeight));
        int limit=max(count,viewportHeight);
        return trackTop+(limit==0?0:(int)Math.round(position*travel/limit));
    }

    public void animate(int count,int viewportHeight){
        double limit=max(count,viewportHeight);
        target=clamp(target,0,limit);
        position=clamp(position,0,limit);
        position+=(target-position)*0.28;
        if(Math.abs(target-position)<0.25)position=target;
    }

    public int hit(double mouseY,int viewportTop,int count,int viewportHeight){
        if(mouseY<viewportTop||mouseY>=viewportTop+viewportHeight)return -1;
        double local=mouseY-viewportTop-Math.round(-position);
        int index=(int)Math.floor(local/stride);
        if(index<0||index>=count)return -1;
        double inside=local-index*stride;
        return inside>=0&&inside<cardHeight?index:-1;
    }

    public int max(int count,int viewportHeight){
        return maxFor(count,viewportHeight,cardHeight,gap);
    }

    public static int maxFor(int count,int viewportHeight,int cardHeight,int gap){
        return Math.max(0,count*(cardHeight+gap)-gap-viewportHeight);
    }

    public static int thumbHeightFor(int count,int viewportHeight,int trackHeight,int cardHeight,int gap){
        int limit=maxFor(count,viewportHeight,cardHeight,gap);
        return limit==0?trackHeight:Math.min(trackHeight,Math.max(18,(int)Math.round(
                (double)trackHeight*viewportHeight/(viewportHeight+limit))));
    }

    private static double clamp(double v,double min,double max){
        return Math.max(min,Math.min(max,v));
    }

}
