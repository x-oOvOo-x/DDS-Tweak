package ddstweak.feature.materialsupply;

/** Local display policy; never grants access to a material source. */
final class MaterialAreaRenderPolicy {
    static final double OUTLINE_DISTANCE=96.0, LABEL_DISTANCE=64.0;

    private MaterialAreaRenderPolicy(){}

    static boolean shouldRender(MaterialArea area,String dimension){
        return area!=null&&area.visible&&dimension!=null&&dimension.equals(area.dimension);
    }

    /** Stable color under rename, edit, reordering and reconnect. */
    static int colorRgb(String id){
        int hash=id.hashCode();
        return java.awt.Color.HSBtoRGB((hash&0xFFFF)/65536.0F,0.65F,0.95F)&0xFFFFFF;
    }

    static boolean nearby(MaterialArea area,double x,double y,double z,double distance){
        double dx=axisDistance(x,area.minX,area.maxX+1.0);
        double dy=axisDistance(y,area.minY,area.maxY+1.0);
        double dz=axisDistance(z,area.minZ,area.maxZ+1.0);
        return dx*dx+dy*dy+dz*dz<=distance*distance;
    }

    private static double axisDistance(double v,double min,double max){
        return v<min?min-v:v>max?v-max:0;
    }
}
