package ddstweak.feature.materialsupply;

import ddstweak.gui.DdsListScroll;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MaterialSupplySelectionTest {
    @Test void previewBoundsAndCandidateUseInclusiveCoordinates(){
        BlockPos a=new BlockPos(0,0,0),b=new BlockPos(15,7,11);
        SelectionPreview p=new SelectionPreview(a,null,b,true);
        assertEquals(b,p.end());
        assertEquals("16 × 8 × 12 | 1536",p.size());
        assertTrue(SelectionPreview.valid(a,b));
        assertTrue(SelectionPreview.valid(b,a));
        assertTrue(SelectionPreview.valid(a,new BlockPos(63,0,0)));
        assertFalse(SelectionPreview.valid(a,new BlockPos(64,0,0)));
        assertTrue(SelectionPreview.valid(a,new BlockPos(63,3,63)));
        assertFalse(SelectionPreview.valid(a,new BlockPos(63,4,63)));
        assertFalse(SelectionPreview.valid(a,new BlockPos(127,127,127)));
        assertFalse(SelectionPreview.valid(a,new BlockPos(Integer.MIN_VALUE,0,0)));
        assertEquals(b,new SelectionPreview(a,b,new BlockPos(100,0,0),true).end());
    }

    @Test void expansionIncludesTargetAndNeverShrinksOrSwapsCorners(){
        BlockPos a=new BlockPos(10,0,10),b=new BlockPos(5,2,5);
        SelectionAdjustment inside=SelectionAdjustment.expand(a,b,new BlockPos(8,1,8));
        assertEquals(a,inside.first);
        assertEquals(b,inside.second);
        SelectionAdjustment expanded=SelectionAdjustment.expand(a,b,new BlockPos(12,-2,3));
        assertEquals(new BlockPos(12,-2,10),expanded.first);
        assertEquals(new BlockPos(5,2,3),expanded.second);
        SelectionAdjustment flat=SelectionAdjustment.expand(a,a,new BlockPos(10,-1,15));
        assertEquals(new BlockPos(10,-1,10),flat.first);
        assertEquals(new BlockPos(10,0,15),flat.second);
        SelectionAdjustment oversized=SelectionAdjustment.expand(a,b,new BlockPos(200,0,10));
        assertFalse(SelectionPreview.valid(oversized.first,oversized.second));
    }

    @Test void middleClickShrinksOneNearestMovableFaceAndPreservesCornerOrder(){
        BlockPos a=new BlockPos(10,0,0),b=new BlockPos(0,0,8);
        SelectionAdjustment inside=SelectionAdjustment.adjust(a,b,new BlockPos(9,0,4));
        assertEquals(new BlockPos(9,0,0),inside.first);
        assertEquals(b,inside.second);
        SelectionAdjustment outside=SelectionAdjustment.adjust(inside.first,inside.second,new BlockPos(10,0,4));
        assertEquals(a,outside.first);
        assertEquals(b,outside.second);
        SelectionAdjustment flat=SelectionAdjustment.adjust(a,b,new BlockPos(1,0,4));
        assertEquals(a,flat.first);
        assertEquals(new BlockPos(1,0,8),flat.second);
        BlockPos one=new BlockPos(1,2,3);
        assertEquals(one,SelectionAdjustment.adjust(one,one,one).first);
    }

    @Test void wheelMovesBothCornersBySameCardinalOffset(){
        BlockPos a=new BlockPos(10,0,10),b=new BlockPos(5,2,5);
        SelectionAdjustment forward=SelectionAdjustment.move(a,b,-0.9,0.1,0.2,2);
        assertEquals(new BlockPos(8,0,10),forward.first);
        assertEquals(new BlockPos(3,2,5),forward.second);
        SelectionAdjustment back=SelectionAdjustment.move(forward.first,forward.second,-0.9,0.1,0.2,-2);
        assertEquals(a,back.first);assertEquals(b,back.second);
        SelectionAdjustment up=SelectionAdjustment.move(a,b,0.1,0.95,0.2,1);
        assertEquals(new BlockPos(10,1,10),up.first);
        assertEquals(new BlockPos(5,3,5),up.second);
        assertEquals(new SelectionPreview(a,b,null,true).size(),
                new SelectionPreview(up.first,up.second,null,true).size());
        assertThrows(ArithmeticException.class,()->SelectionAdjustment.move(
                new BlockPos(Integer.MAX_VALUE,0,0),b,1,0,0,1));
    }

    @Test void sharedScrollHitTracksPaintedGeometry(){
        DdsListScroll scroll=new DdsListScroll(52,6);
        scroll.scrollToFraction(0.53,20,180);
        for(int i=0;i<20;i++){
            int y=scroll.top(100,i);
            if(y>=100&&y+52<=280){
                assertEquals(i,scroll.hit(y,100,20,180));
                if(y+52<280)assertEquals(-1,scroll.hit(y+52,100,20,180));
            }
        }
        scroll.scrollToFraction(1,20,180);
        assertEquals(280,scroll.top(100,19)+52);
    }
}
