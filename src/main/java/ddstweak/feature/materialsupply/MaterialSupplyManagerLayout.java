package ddstweak.feature.materialsupply;

import ddstweak.feature.carpetrules.CarpetRuleScreenLayout;
import ddstweak.feature.carpetrules.CarpetRuleListScroll;

/** Shared Carpet manager three-column layout with SMS-specific contents. */
public final class MaterialSupplyManagerLayout {
    public final int x,y,w,h,leftX,leftW,rightX,rightW,contentY,contentH;
    public final int sidebarX,sidebarW,tabY,toolY,listY,listRows,pagerY,footerY,rowHeight,rowStep;
    public final boolean compact;
    public static final int ROW_HEIGHT=CarpetRuleListScroll.CARD_HEIGHT, ROW_STEP=CarpetRuleListScroll.STRIDE;

    private MaterialSupplyManagerLayout(int screenW,int screenH){
        compact=!CarpetRuleScreenLayout.wide(screenW)||screenH<420;
        w=compact?Math.min(880,Math.max(0,screenW-16)):Math.min(960,screenW);
        h=compact?Math.min(512,Math.max(0,screenH-12)):Math.min(540,screenH);
        x=(screenW-w)/2;
        y=(screenH-h)/2;
        sidebarX=x+14;
        sidebarW=compact?0:CarpetRuleScreenLayout.sidebarWidth(w);
        if(compact){
            tabY=y+64;toolY=y+87;
            leftX=x+14;leftW=w-28;rightX=leftX;rightW=leftW;
            contentY=y+112;contentH=h-149;
            footerY=y+h-36;pagerY=contentY+5;
            rowHeight=ROW_HEIGHT;rowStep=ROW_STEP;listY=contentY+35;
            listRows=Math.max(1,Math.min(3,(footerY-listY-5)/rowStep));
        }else{
            contentY=y+50;contentH=h-65;
            tabY=contentY+8;toolY=contentY+6;
            leftX=sidebarX+sidebarW+8;
            leftW=CarpetRuleScreenLayout.middleWidth(x+w-14-leftX-8);
            rightX=leftX+leftW+8;rightW=x+w-14-rightX;
            footerY=contentY+contentH-40;pagerY=contentY+contentH-8;
            rowHeight=ROW_HEIGHT;rowStep=ROW_STEP;listY=contentY+35;
            listRows=Math.max(1,(Math.min(footerY,pagerY)-listY-1+rowStep-rowHeight)/rowStep);
        }
    }

    public int areaTabX(){return sidebarX+(compact?0:6);}
    public int areaTabY(){return tabY;}
    public int groupTabX(){return compact?sidebarX+97:areaTabX();}
    public int groupTabY(){return compact?tabY:tabY+26;}
    public int tabWidth(){return compact?91:sidebarW-12;}
    public int globalToggleY(){return contentY+contentH-78;}
    public int smsToggleY(){return contentY+contentH-54;}
    public int remoteToggleY(){return contentY+contentH-30;}
    public int groupCreateY(){return groupTabY()+24;}
    public int groupAddX(){return groupTabX()+tabWidth()-40;}
    public int groupFirstY(){return groupTabY()+25;}
    public int groupCapacity(){return Math.max(1,(globalToggleY()-27-groupFirstY())/21);}
    public int cardLeft(){return leftX+10;}
    public int cardRight(){return leftX+leftW-10;}
    public int toggleX(){return CarpetRuleListScroll.switchX(cardRight());}
    public int memberToggleX(){return cardRight()-39;}
    public static final int MEMBERSHIP_BUTTON_WIDTH=80, MEMBERSHIP_BUTTON_HEIGHT=20;
    public int membershipButtonX(){return cardRight()-6-MEMBERSHIP_BUTTON_WIDTH;}
    public int membershipButtonY(int rowTop){return rowTop+(rowHeight-MEMBERSHIP_BUTTON_HEIGHT)/2;}
    public int membershipTextRight(){return membershipButtonX()-94;}
    public int editX(){return CarpetRuleListScroll.saveX(cardRight())+1;}
    public int deleteX(){return CarpetRuleListScroll.favoriteX(cardRight())+1;}
    public int actionY(int rowTop){return rowTop+(rowHeight-18)/2;}
    public int switchY(int rowTop){return rowTop+(rowHeight-14)/2;}
    public int detailVisibilityY(){return compact?detailActionY()-48:contentY+125;}
    public int detailActionY(){return compact?y+h-76:contentY+contentH-28;}

    public static MaterialSupplyManagerLayout of(int screenW,int screenH){
        return new MaterialSupplyManagerLayout(screenW,screenH);
    }
}
