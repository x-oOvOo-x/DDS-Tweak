package ddstweak.feature.minihudpreview;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MiniHudIndependentPreviewTest {
    @Test void rendersOnlyWhenGlobalToggleIsOffAndBothPreviewControlsPermitIt() {
        assertTrue(MiniHudIndependentPreview.shouldRender(true, false, true, true));
        assertFalse(MiniHudIndependentPreview.shouldRender(false, false, true, true));
        assertFalse(MiniHudIndependentPreview.shouldRender(true, true, true, true));
        assertFalse(MiniHudIndependentPreview.shouldRender(true, false, false, true));
        assertFalse(MiniHudIndependentPreview.shouldRender(true, false, true, false));
    }
}
