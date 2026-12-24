package ddstweak.gui.tooltip;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * A semantic row in a reusable styled tooltip.
 * 可复用样式提示中的语义行。
 */
public final class TooltipLine {
    public enum Kind { TITLE, DESCRIPTION, COMMAND, SPACER, DIVIDER }

    public final Component component;
    public final Kind kind;

    private TooltipLine(Component component,Kind kind){
        this.component=component;
        this.kind=kind;
    }

    public static TooltipLine title(Component component){return new TooltipLine(component,Kind.TITLE);}
    public static TooltipLine description(Component component){return new TooltipLine(component,Kind.DESCRIPTION);}
    public static TooltipLine command(Component component){return new TooltipLine(component,Kind.COMMAND);}
    public static TooltipLine spacer(){return new TooltipLine(null,Kind.SPACER);}

    public static List<Component> components(List<TooltipLine> lines){
        List<Component> result=new ArrayList<>(lines.size());
        for(TooltipLine line:lines)if(line.kind!=Kind.SPACER&&line.kind!=Kind.DIVIDER)result.add(line.component);
        return result;
    }
}
