package ddstweak.feature;

import ddstweak.gui.DdsUiPalette;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ManagerTogglePaletteTest {
    @Test void hoverPreservesEnabledAndDisabledColorFamilies(){
        assertEquals(0xFF307657,DdsUiPalette.toggleTrack(true,false));
        assertEquals(0xFF529477,DdsUiPalette.toggleTrack(true,true));
        assertEquals(0xFF555C66,DdsUiPalette.toggleTrack(false,false));
        assertEquals(0xFF707984,DdsUiPalette.toggleTrack(false,true));
        assertNotEquals(DdsUiPalette.toggleTrack(true,true),DdsUiPalette.toggleTrack(false,true));
    }
}
