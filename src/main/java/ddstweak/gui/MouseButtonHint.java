package ddstweak.gui;

import ddstweak.platform.minecraft.MinecraftCompat;
import net.minecraft.network.chat.Component;
//#if MC >= 11600
import net.minecraft.network.chat.Style;
//#if MC >= 12109
import net.minecraft.network.chat.FontDescription;
//#endif
//#endif

/** Mouse glyphs for styled UI hints. / 为界面操作提示提供鼠标字形。 */
public enum MouseButtonHint {
    LEFT("\uE000"), RIGHT("\uE001"), MIDDLE("\uE002");

    //#if MC >= 12109
    private static final Style ICON_STYLE = Style.EMPTY.withFont(
            new FontDescription.Resource(MinecraftCompat.id("dds-tweak", "mouse_buttons")));
    //#elseif MC >= 11600
    //$$ private static final Style ICON_STYLE = Style.EMPTY.withFont(
    //$$         MinecraftCompat.id("dds-tweak", "mouse_buttons"));
    //#endif

    private final String glyph;

    MouseButtonHint(String glyph) {
        this.glyph = glyph;
    }

    public Component icon() {
        //#if MC >= 11900
        return Component.literal(glyph).withStyle(ICON_STYLE);
        //#elseif MC >= 11600
        //$$ return new net.minecraft.network.chat.TextComponent(glyph).withStyle(ICON_STYLE);
        //#else
        //$$ return MinecraftCompat.literal("");
        //#endif
    }

    public Component label(Component text) {
        //#if MC >= 11900
        return Component.empty().append(icon()).append(" ").append(text);
        //#elseif MC >= 11600
        //$$ return new net.minecraft.network.chat.TextComponent("").append(icon()).append(" ").append(text);
        //#else
        //$$ return text;
        //#endif
    }
}
