package ddstweak.gui.tooltip;

//#if MC >= 12106
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

final class TooltipContentComponentTest {
    @Test void descriptionAndCommandScalesRemainDistinct(){
        assertEquals(0.90F,TooltipContentComponent.scaleFor(TooltipLine.Kind.DESCRIPTION));
        assertEquals(0.85F,TooltipContentComponent.scaleFor(TooltipLine.Kind.COMMAND));
        assertEquals(1.0F,TooltipContentComponent.scaleFor(TooltipLine.Kind.TITLE));
    }

    @Test void scaledWidthsRoundUpAndCommandBackgroundAddsSymmetricPadding(){
        assertEquals(18,TooltipContentComponent.scaledWidth(20,0.90F));
        assertEquals(9,TooltipContentComponent.scaledWidth(10,0.85F));
        assertEquals(15,TooltipContentComponent.commandWidth(9));
    }

    @Test void commandRowsUseTheTranslucentGrayBackground(){
        assertEquals(0x88404040,TooltipContentComponent.COMMAND_BACKGROUND);
    }

    @Test void commandTextMovesDownOnePixelInsideItsBackground(){
        int scaledTextHeight=TooltipContentComponent.scaledHeight(10,0.85F);
        int rowHeight=TooltipContentComponent.commandHeight(scaledTextHeight);
        int centeredOffset=(rowHeight-scaledTextHeight)/2;
        int textOffset=TooltipContentComponent.commandTextOffsetY(rowHeight,scaledTextHeight);
        assertEquals(9,scaledTextHeight);
        assertEquals(11,rowHeight);
        assertEquals(centeredOffset+1,textOffset);
    }

    @Test void singleComponentHeightCompensatesVanillaAdjustmentAndKeepsTwoPixelBottomGap(){
        int contentHeight=100;
        int componentHeight=TooltipContentComponent.tooltipHeight(contentHeight);
        int vanillaMeasuredHeight=componentHeight-TooltipContentComponent.SINGLE_COMPONENT_HEIGHT_COMPENSATION;
        int outerFrameBottom=vanillaMeasuredHeight+TooltipContentComponent.VANILLA_TOOLTIP_BOTTOM_PADDING;
        int lastCommandBottom=contentHeight+1;
        assertEquals(102,componentHeight);
        assertEquals(2,outerFrameBottom-lastCommandBottom);
    }
}
//#endif
