package ddstweak.feature.silentautoeat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AutoEatRetryTest {
    @Test void failedFoodDoesNotBlockAlternativesAfterShortBackoff(){
        AutoEatRetry retry=new AutoEatRetry();
        retry.failed("minecraft:bread",100);
        assertFalse(retry.ready(109));
        assertTrue(retry.ready(110));
        assertFalse(retry.allows("minecraft:bread",110));
        assertTrue(retry.allows("minecraft:carrot",110));
        assertFalse(retry.allows("minecraft:bread",199));
        assertTrue(retry.ready(200));
        assertTrue(retry.allows("minecraft:bread",200));
    }

    @Test void noCandidateBacksOffAndSessionResetClearsAllFailures(){
        AutoEatRetry retry=new AutoEatRetry();
        retry.failed("minecraft:bread",100);
        retry.noCandidate(109);
        assertFalse(retry.ready(118));
        assertTrue(retry.ready(119));
        retry.reset();
        assertTrue(retry.ready(119));
        assertTrue(retry.allows("minecraft:bread",119));
    }
}
