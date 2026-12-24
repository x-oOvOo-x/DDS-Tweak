package ddstweak.feature.carpetrules;

/** Stable coordinate model shared by painting, hover, and mouse hit-testing. */
public final class CarpetRuleListScroll {
    public static final int CARD_HEIGHT=36;
    public static final int CARD_GAP=6;
    public static final int STRIDE=CARD_HEIGHT+CARD_GAP;
    public static final int STAR_WIDTH=20,SWITCH_WIDTH=33,SWITCH_HEIGHT=14,CHOICE_WIDTH=68;
    public static int valueShift(boolean vanillaGameRules){return vanillaGameRules?24:0;}
    public static int favoriteX(int cardRight){return cardRight-25;}
    public static int saveX(int cardRight){return cardRight-49;}
    public static int switchX(int cardRight){return cardRight-93;}
    public static int choiceX(int cardRight){return switchX(cardRight)+SWITCH_WIDTH-CHOICE_WIDTH;}

    private final ddstweak.gui.DdsListScroll scroll=new ddstweak.gui.DdsListScroll(CARD_HEIGHT,CARD_GAP);
    public void reset(){scroll.reset();}
    public double position(){return scroll.position();}
    public int top(int top,int index){return scroll.top(top,index);}
    public void wheel(double amount,int count,int height){scroll.wheel(amount,count,height);}
    public void scrollToFraction(double fraction,int count,int height){scroll.scrollToFraction(fraction,count,height);}
    public static int thumbHeight(int count,int height,int track){return ddstweak.gui.DdsListScroll.thumbHeightFor(count,height,track,CARD_HEIGHT,CARD_GAP);}
    public int thumbTop(int top,int count,int height,int track){return scroll.thumbTop(top,count,height,track);}
    public void animate(int count,int height){scroll.animate(count,height);}
    public int hit(double y,int top,int count,int height){return scroll.hit(y,top,count,height);}
    public static int max(int count,int height){return ddstweak.gui.DdsListScroll.maxFor(count,height,CARD_HEIGHT,CARD_GAP);}
}
