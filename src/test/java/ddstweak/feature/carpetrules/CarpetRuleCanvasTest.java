package ddstweak.feature.carpetrules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class CarpetRuleCanvasTest {
    @Test void commonFullScreenSizesKeepTheSameLogicalLayout(){
        assertScale(960,540,1.0);
        assertScale(640,360,2.0/3.0);
        assertScale(480,270,0.5);
        assertScale(1920,1080,2.0);
    }

    @Test void nonWidescreenWindowCentersCanvasWithoutStretching(){
        CarpetRuleCanvas canvas=CarpetRuleCanvas.fit(256,192);
        assertEquals(256.0/960.0,canvas.scale(),1.0e-9);
        assertEquals(0,canvas.left(),1.0e-9);
        assertEquals(24,canvas.top(),1.0e-9);
        assertEquals(0,canvas.x(canvas.left()),1.0e-9);
        assertEquals(0,canvas.y(canvas.top()),1.0e-9);
        assertEquals(960,canvas.x(canvas.left()+960*canvas.scale()),1.0e-9);
        assertEquals(540,canvas.y(canvas.top()+540*canvas.scale()),1.0e-9);
    }

    @Test void pointerMappingIsInvertibleForFractionalGuiSizes(){
        CarpetRuleCanvas canvas=CarpetRuleCanvas.fit(853,480);
        double logicalX=731.25,logicalY=249.75;
        assertEquals(logicalX,canvas.x(canvas.left()+logicalX*canvas.scale()),1.0e-9);
        assertEquals(logicalY,canvas.y(canvas.top()+logicalY*canvas.scale()),1.0e-9);
    }

    private static void assertScale(int width,int height,double expected){
        CarpetRuleCanvas canvas=CarpetRuleCanvas.fit(width,height);
        assertEquals(expected,canvas.scale(),1.0e-9);
        assertEquals(0,canvas.left(),1.0e-9);
        assertEquals(0,canvas.top(),1.0e-9);
    }
}
