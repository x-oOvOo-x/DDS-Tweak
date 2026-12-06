package ddstweak.feature.carpetrules;

/** Pure layout geometry; the three screens use the same virtual coordinates. */
final class CarpetRuleCanvas {
    static final int WIDTH=960,HEIGHT=540;
    private final double scale,left,top;

    private CarpetRuleCanvas(double scale,double left,double top){
        this.scale=scale;
        this.left=left;
        this.top=top;
    }

    static CarpetRuleCanvas fit(int width,int height){
        double scale=Math.min(Math.max(1,width)/(double)WIDTH,
                Math.max(1,height)/(double)HEIGHT);
        return new CarpetRuleCanvas(scale,(width-WIDTH*scale)/2.0,
                (height-HEIGHT*scale)/2.0);
    }

    double scale(){return scale;}
    double left(){return left;}
    double top(){return top;}
    double x(double actualX){return (actualX-left)/scale;}
    double y(double actualY){return (actualY-top)/scale;}
}
