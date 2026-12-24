package ddstweak.feature.materialsupply;

import net.minecraft.core.BlockPos;

/** Immutable transient geometry shared by keyboard and mouse selection. */
final class SelectionPreview {
    final BlockPos first,second,candidate;
    final boolean selecting;
    SelectionPreview(BlockPos first,BlockPos second,BlockPos candidate,boolean selecting){
        this.first=first;this.second=second;this.candidate=candidate;this.selecting=selecting;
    }
    BlockPos end(){return second!=null?second:candidate;}
    static long span(int a,int b){return Math.abs((long)a-b)+1;}
    static boolean valid(BlockPos a,BlockPos b){
        if(a==null||b==null)return false;
        long x=span(a.getX(),b.getX()),y=span(a.getY(),b.getY()),z=span(a.getZ(),b.getZ());
        return x<=MaterialArea.MAX_SPAN&&y<=MaterialArea.MAX_SPAN&&z<=MaterialArea.MAX_SPAN
                &&x*y*z<=MaterialArea.MAX_VOLUME;
    }
    String size(){
        BlockPos b=end();
        if(first==null||b==null)return "";
        long x=span(first.getX(),b.getX()),y=span(first.getY(),b.getY()),z=span(first.getZ(),b.getZ());
        return x+" × "+y+" × "+z+(valid(first,b)?" | "+(x*y*z):"");
    }
}
