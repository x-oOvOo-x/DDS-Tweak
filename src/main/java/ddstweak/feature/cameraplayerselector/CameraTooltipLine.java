package ddstweak.feature.cameraplayerselector;

import net.minecraft.network.chat.Component;

/** Semantic row in a Camera tooltip. */
final class CameraTooltipLine {
    enum Kind { TITLE, DESCRIPTION, COMMAND, SPACER, DIVIDER }

    final Component component;
    final Kind kind;

    private CameraTooltipLine(Component component,Kind kind){
        this.component=component;
        this.kind=kind;
    }

    static CameraTooltipLine title(Component component){return new CameraTooltipLine(component,Kind.TITLE);}
    static CameraTooltipLine description(Component component){return new CameraTooltipLine(component,Kind.DESCRIPTION);}
    static CameraTooltipLine command(Component component){return new CameraTooltipLine(component,Kind.COMMAND);}
    static CameraTooltipLine spacer(){return new CameraTooltipLine(null,Kind.SPACER);}
}
