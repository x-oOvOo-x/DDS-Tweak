package ddstweak.feature.materialsupply;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

final class MaterialRegionOutlineGeometryTest {
    @Test void twelveBarsCoverAllCornersWithoutVolumeOverlap(){
        List<double[]> bars=new ArrayList<>();
        MaterialRegionOutlineGeometry.forEachBar(-3,2,-5,4,3,6,0.0625,
                (x1,y1,z1,x2,y2,z2)->bars.add(new double[]{x1,y1,z1,x2,y2,z2}));
        assertEquals(12,bars.size());
        for(double[] bar:bars){
            for(int axis=0;axis<3;axis++)assertTrue(bar[axis+3]>bar[axis]);
        }
        for(int i=0;i<bars.size();i++){
            for(int j=i+1;j<bars.size();j++){
                double[] a=bars.get(i),b=bars.get(j);
                boolean overlap=true;
                for(int axis=0;axis<3;axis++){
                    overlap &= Math.min(a[axis+3],b[axis+3])>Math.max(a[axis],b[axis]);
                }
                assertFalse(overlap);
            }
        }
        for(double x:new double[]{-3,4}){
            for(double y:new double[]{2,3}){
                for(double z:new double[]{-5,6}){
                    assertTrue(bars.stream().anyMatch(b->b[0]<x&&x<b[3]&&b[1]<y&&y<b[4]&&b[2]<z&&z<b[5]));
                }
            }
        }
    }

    @Test void rejectsDegenerateWidths(){
        assertThrows(IllegalArgumentException.class,()->MaterialRegionOutlineGeometry.forEachBar(0,0,0,1,1,1,0,(a,b,c,d,e,f)->{}));
        assertThrows(IllegalArgumentException.class,()->MaterialRegionOutlineGeometry.forEachBar(0,0,0,1,1,1,1,(a,b,c,d,e,f)->{}));
    }
}
