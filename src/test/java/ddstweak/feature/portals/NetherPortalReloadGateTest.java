package ddstweak.feature.portals;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NetherPortalReloadGateTest {
    @Test void sameValueNotificationsDoNotStartAnotherReload() {
        NetherPortalReloadGate gate = new NetherPortalReloadGate(false);
        gate.request(false);
        assertFalse(gate.begin());
        gate.request(true);
        assertTrue(gate.begin());
        gate.request(true);
        assertFalse(gate.begin());
        gate.finish();
        gate.request(true);
        assertFalse(gate.begin());
        gate.request(false);
        assertTrue(gate.begin());
        gate.finish();
        assertFalse(gate.begin());
    }

    @Test void changesDuringReloadAreCoalescedToLatestValue() {
        NetherPortalReloadGate gate = new NetherPortalReloadGate(false);
        gate.request(true);
        assertTrue(gate.begin());
        gate.request(false);
        assertFalse(gate.begin());
        gate.request(true);
        gate.finish();
        assertFalse(gate.begin());
        gate.request(false);
        assertTrue(gate.begin());
        gate.request(true);
        assertFalse(gate.begin());
        gate.finish();
        assertTrue(gate.begin());
        gate.finish();
        assertFalse(gate.begin());
    }

    @Test void loadedEnabledSettingDoesNotCauseSameValueReload() {
        NetherPortalReloadGate gate = new NetherPortalReloadGate(true);
        gate.request(true);
        assertFalse(gate.begin());
        gate.request(false);
        assertTrue(gate.begin());
    }
}
