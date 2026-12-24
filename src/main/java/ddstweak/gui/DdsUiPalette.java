package ddstweak.gui;

/** DT's shared custom-GUI surface and state colors. */
public final class DdsUiPalette {
    public static final int PANEL = 0x66000000;
    public static final int ROW = 0xE52B2D32;
    public static final int HOVER = 0xEC35383D;
    public static final int SELECTED = 0xE6254335;

    public static int toggleTrack(boolean enabled,boolean hovered){
        return enabled?(hovered?0xFF529477:0xFF307657)
                :(hovered?0xFF707984:0xFF555C66);
    }

    private DdsUiPalette() {}
}
