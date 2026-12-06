package ddstweak.feature.cameraplayerselector;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CameraPlayerRowLayoutTest {
    @Test void nineFullSlotsFitInNormalWindowsAndShrinkWithoutOverlappingLabels(){
        int normal=CameraPlayerRowLayout.panelLeft(960,65,9);
        assertEquals(9,CameraPlayerRowLayout.capacity(960,normal,65,9));
        int narrow=CameraPlayerRowLayout.panelLeft(240,65,9);
        int count=CameraPlayerRowLayout.capacity(240,narrow,65,9);
        assertTrue(count>=1&&count<9);
        assertTrue((240-CameraPlayerRowLayout.rowWidth(count))/2-9>=narrow+65+6);
        assertEquals(3,CameraPlayerRowLayout.capacity(960,normal,65,3));
    }

    @Test void namesTruncateWithoutSplittingUnicodeAndFitSlot(){
        assertEquals("abc",CameraPlayerRowLayout.fitName("abc",3,String::length));
        assertEquals("ab…",CameraPlayerRowLayout.fitName("abcdef",3,String::length));
        assertEquals("…",CameraPlayerRowLayout.fitName("😀x",2,String::length));
        assertEquals("",CameraPlayerRowLayout.fitName("abc",0,String::length));
    }
}
