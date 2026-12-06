package ddstweak.gui;

//#if MC >= 12106
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

/** A native tooltip layout-only component; no texture or text is rendered. */
public final class TooltipSpacer implements ClientTooltipComponent {
    public static final TooltipSpacer THREE_PIXELS=new TooltipSpacer();
    private TooltipSpacer(){}
    @Override public int getHeight(Font font){return 3;}
    @Override public int getWidth(Font font){return 0;}
}
//#endif
