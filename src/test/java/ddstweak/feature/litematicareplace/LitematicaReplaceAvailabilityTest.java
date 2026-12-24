package ddstweak.feature.litematicareplace;

import ddstweak.feature.litematicareplace.runtime.LitematicaReplaceAvailability;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class LitematicaReplaceAvailabilityTest {
    @Test
    void enablesEveryStablePatchBetweenReviewedEndpoints() {
        checkRange("1.21.11", "0.26.", 10, 17);
        checkRange("26.1.2", "0.27.", 8, 15);
        checkRange("26.2", "0.28.", 2, 9);
        checkRange("26.3", "0.29.", 0, 2);
        assertTrue(LitematicaReplaceAvailability.supports("26.4", "0.30.0"));
        assertTrue(LitematicaReplaceAvailability.supports("26.4", "0.30.2"));
        assertFalse(LitematicaReplaceAvailability.supports("26.4", "0.30.1"));
        assertFalse(LitematicaReplaceAvailability.supports("26.4", "0.30.3"));
        checkRange("26.4.1", "0.30.", 2, 2);
    }

    private static void checkRange(String game, String prefix, int min, int max) {
        for (int patch = 0; patch <= max + 1; patch++) {
            String version = prefix + patch;
            assertEquals(patch >= min && patch <= max,
                    LitematicaReplaceAvailability.supports(game, version), game + " / " + version);
        }
    }

    @Test
    void refusesMissingUnknownCrossVersionAndMalformedPairs() {
        assertFalse(LitematicaReplaceAvailability.supports("1.21.10", "0.26.14"));
        assertFalse(LitematicaReplaceAvailability.supports("1.21.11", ""));
        assertFalse(LitematicaReplaceAvailability.supports("1.21.11", "0.29.0"));
        assertFalse(LitematicaReplaceAvailability.supports("26.1.2", "0.28.9"));
        assertFalse(LitematicaReplaceAvailability.supports("26.2", "0.28.99"));
        assertFalse(LitematicaReplaceAvailability.supports("26.2", "0.28.06"));
        assertFalse(LitematicaReplaceAvailability.supports("26.2", "0.28.6-beta.1"));
        assertFalse(LitematicaReplaceAvailability.supports("26.2", "0.28."));
        assertFalse(LitematicaReplaceAvailability.supports("26.2", "0.28.99999999999"));
        assertFalse(LitematicaReplaceAvailability.supports("26.3", "0.29.3"));
        assertFalse(LitematicaReplaceAvailability.supports("26.4", "0.29.2"));
        assertFalse(LitematicaReplaceAvailability.supports("26.4", "0.30.0-beta.1"));
    }
}
