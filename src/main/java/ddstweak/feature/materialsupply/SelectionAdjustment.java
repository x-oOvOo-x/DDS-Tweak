package ddstweak.feature.materialsupply;

import net.minecraft.core.BlockPos;

/** Local cuboid adjustments. Preserve the identity/order of both marked corners. */
final class SelectionAdjustment {
    final BlockPos first,second;

    private SelectionAdjustment(BlockPos first,BlockPos second){
        this.first=first;this.second=second;
    }

    /** Outside grows; inside moves the nearest movable face, ignoring flat axes.
     * Ties use X/Y/Z then the lower face. */
    static SelectionAdjustment adjust(BlockPos a,BlockPos b,BlockPos target){
        int[] first={a.getX(),a.getY(),a.getZ()},second={b.getX(),b.getY(),b.getZ()};
        int[] t={target.getX(),target.getY(),target.getZ()};
        long best=Long.MAX_VALUE;
        int axis=-1;
        boolean moveFirst=false;
        for(int i=0;i<3;i++){
            int lo=Math.min(first[i],second[i]),hi=Math.max(first[i],second[i]);
            if(t[i]<lo||t[i]>hi)return expand(a,b,target);
            long low=(long)t[i]-lo,high=(long)hi-t[i];
            if(low>0&&low<best){best=low;axis=i;moveFirst=first[i]<=second[i];}
            if(high>0&&high<best){best=high;axis=i;moveFirst=first[i]>second[i];}
        }
        if(axis>=0)(moveFirst?first:second)[axis]=t[axis];
        return new SelectionAdjustment(new BlockPos(first[0],first[1],first[2]),
                new BlockPos(second[0],second[1],second[2]));
    }
    static SelectionAdjustment expand(BlockPos a,BlockPos b,BlockPos target){
        return new SelectionAdjustment(
                new BlockPos(expandFirst(a.getX(),b.getX(),target.getX()),
                        expandFirst(a.getY(),b.getY(),target.getY()),
                        expandFirst(a.getZ(),b.getZ(),target.getZ())),
                new BlockPos(expandSecond(a.getX(),b.getX(),target.getX()),
                        expandSecond(a.getY(),b.getY(),target.getY()),
                        expandSecond(a.getZ(),b.getZ(),target.getZ())));
    }

    private static int expandFirst(int a,int b,int t){
        return a<=b?Math.min(a,t):Math.max(a,t);
    }

    private static int expandSecond(int a,int b,int t){
        return a<=b?Math.max(b,t):Math.min(b,t);
    }

    /** One cardinal axis, including up/down, selected by the largest view component. */
    static SelectionAdjustment move(BlockPos a,BlockPos b,double x,double y,double z,int steps){
        int dx=0,dy=0,dz=0;
        double ax=Math.abs(x),ay=Math.abs(y),az=Math.abs(z);
        if(ay>=ax&&ay>=az)dy=y>=0?steps:-steps;
        else if(ax>=az)dx=x>=0?steps:-steps;
        else dz=z>=0?steps:-steps;
        return new SelectionAdjustment(offset(a,dx,dy,dz),offset(b,dx,dy,dz));
    }

    private static BlockPos offset(BlockPos p,int dx,int dy,int dz){
        return new BlockPos(Math.addExact(p.getX(),dx),Math.addExact(p.getY(),dy),Math.addExact(p.getZ(),dz));
    }
}
