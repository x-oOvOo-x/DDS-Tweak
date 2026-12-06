package ddstweak.feature.cameraplayerselector;

//#if MC >= 12106
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

final class CameraTooltipContentComponentTest {
    @Test void descriptionAndCommandScalesRemainDistinct(){
        assertEquals(0.90F,CameraTooltipContentComponent.scaleFor(CameraTooltipLine.Kind.DESCRIPTION));
        assertEquals(0.85F,CameraTooltipContentComponent.scaleFor(CameraTooltipLine.Kind.COMMAND));
        assertEquals(1.0F,CameraTooltipContentComponent.scaleFor(CameraTooltipLine.Kind.TITLE));
    }

    @Test void scaledWidthsRoundUpAndCommandBackgroundAddsSymmetricPadding(){
        assertEquals(18,CameraTooltipContentComponent.scaledWidth(20,0.90F));
        assertEquals(9,CameraTooltipContentComponent.scaledWidth(10,0.85F));
        assertEquals(15,CameraTooltipContentComponent.commandWidth(9));
    }

    @Test void commandTextMovesDownOnePixelInsideItsBackground(){
        int scaledTextHeight=CameraTooltipContentComponent.scaledHeight(10,0.85F);
        int rowHeight=CameraTooltipContentComponent.commandHeight(scaledTextHeight);
        int centeredOffset=(rowHeight-scaledTextHeight)/2;
        int textOffset=CameraTooltipContentComponent.commandTextOffsetY(rowHeight,scaledTextHeight);
        assertEquals(9,scaledTextHeight);
        assertEquals(11,rowHeight);
        assertEquals(centeredOffset+1,textOffset);
    }

    @Test void singleComponentHeightCompensatesVanillaAdjustmentAndKeepsTwoPixelBottomGap(){
        int contentHeight=100;
        int componentHeight=CameraTooltipContentComponent.tooltipHeight(contentHeight);
        int vanillaMeasuredHeight=componentHeight-CameraTooltipContentComponent.SINGLE_COMPONENT_HEIGHT_COMPENSATION;
        int outerFrameBottom=vanillaMeasuredHeight+CameraTooltipContentComponent.VANILLA_TOOLTIP_BOTTOM_PADDING;
        int lastCommandBottom=contentHeight+1;
        assertEquals(102,componentHeight);
        assertEquals(2,outerFrameBottom-lastCommandBottom);
    }
}
//#endif
