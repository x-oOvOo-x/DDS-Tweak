package ddstweak.feature.printerqcamute;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PrinterQcaSoundPolicyTest {
    private final PrinterQcaSoundPolicy policy=new PrinterQcaSoundPolicy();
    private final Object menu=new Object();
    private static final long NOW=1_000_000_000L;

    @Test void supportedVersionsAreExactIntersection() {
        for (String version:new String[]{"1.21.11","26.1.2","26.2","26.3"})
            assertTrue(PrinterQcaSoundPolicy.supportsGameVersion(version),version);
        for (String version:new String[]{"1.21.10","26.1","26.1.1","26.4","26.3-pre1",""})
            assertFalse(PrinterQcaSoundPolicy.supportsGameVersion(version),version);
        assertFalse(PrinterQcaSoundPolicy.supportsGameVersion(null));
    }

    private static final class Session {
        private final boolean clickMode;
        Session(boolean clickMode) { this.clickMode=clickMode; }
    }

    @Test void unmappedPrinterFieldRecognizesOnlyClickMode() {
        assertTrue(PrinterQcaSoundPolicy.isClickMode(new Session(true)));
        assertFalse(PrinterQcaSoundPolicy.isClickMode(new Session(false)));
        assertFalse(PrinterQcaSoundPolicy.isClickMode(new Object()));
        assertFalse(PrinterQcaSoundPolicy.isClickMode(null));
        assertFalse(PrinterQcaSoundPolicy.isClickMode(new Object(){ private final String clickMode="true"; }));
        assertFalse(PrinterQcaSoundPolicy.isClickMode(new Object(){ private static final boolean clickMode=true; }));
    }

    @Test void noEvidenceNeverMutes() {
        assertFalse(policy.consume(true,0,0,0,NOW));
        assertFalse(policy.consume(false,0,0,0,NOW));
    }

    @Test void confirmedOpenAndHiddenCloseAreIndependentlyOneShot() {
        policy.opened(menu,10,64,10,NOW);
        policy.closing(menu,true,11,64,10,NOW+1);
        assertTrue(policy.consume(true,10.125,64,10,NOW+2));
        assertFalse(policy.consume(true,10,64,10,NOW+3));
        assertTrue(policy.consume(false,11,64,10,NOW+4));
        assertFalse(policy.consume(false,11,64,10,NOW+5));
    }

    @Test void otherMenuAndVisibleCloseDoNotMute() {
        policy.opened(menu,0,0,0,NOW);
        policy.closing(new Object(),true,0,0,0,NOW);
        assertFalse(policy.consume(false,0,0,0,NOW));
        policy.closing(menu,false,0,0,0,NOW);
        assertFalse(policy.consume(false,0,0,0,NOW));
        assertFalse(policy.consume(true,0,0,0,NOW));
    }

    @Test void distanceExpiryAndResetFailOpen() {
        policy.opened(menu,0,0,0,NOW);
        assertFalse(policy.consume(true,2,0,0,NOW));
        assertFalse(policy.consume(true,0,0,0,NOW+2_000_000_001L));
        policy.opened(menu,0,0,0,NOW);
        policy.closing(menu,true,0,0,0,NOW);
        policy.reset();
        assertFalse(policy.consume(true,0,0,0,NOW));
        assertFalse(policy.consume(false,0,0,0,NOW));
    }

    @Test void newConfirmedMenuDiscardsPreviousCloseEvidence() {
        policy.opened(menu,0,0,0,NOW);
        policy.closing(menu,true,0,0,0,NOW);
        policy.opened(new Object(),0,0,0,NOW+1);
        assertFalse(policy.consume(false,0,0,0,NOW+2));
        assertTrue(policy.consume(true,0,0,0,NOW+2));
    }
}
