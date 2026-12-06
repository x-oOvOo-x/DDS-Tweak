package ddstweak.network;

import ddstweak.network.ownership.DdsLocalOwnershipDecision;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

final class DdsClientHelloDispatchTest {
    @Test
    void offThreadDefersToVanillaWithoutCheckingOwnershipOrRunningHandler() {
        AtomicInteger ownershipChecks = new AtomicInteger();
        AtomicInteger handlerCalls = new AtomicInteger();

        boolean consumed = DdsClientNetwork.dispatchHello(
                false,
                () -> {
                    ownershipChecks.incrementAndGet();
                    return true;
                },
                handlerCalls::incrementAndGet
        );

        assertFalse(consumed);
        assertEquals(0, ownershipChecks.get());
        assertEquals(0, handlerCalls.get());
    }

    @Test
    void everyTweakOwnedDecisionHandlesHelloOnceAndConsumesIt() {
        DdsLocalOwnershipDecision[] owners = {
                DdsLocalOwnershipDecision.TWEAK_STANDALONE,
                DdsLocalOwnershipDecision.HANDOFF_LEGACY_CUSTOM_PAYLOAD,
                DdsLocalOwnershipDecision.HANDOFF_DDS_PAYLOAD_READER_MAP,
                DdsLocalOwnershipDecision.HANDOFF_DDS_PAYLOAD_CODEC
        };

        for (DdsLocalOwnershipDecision owner : owners) {
            AtomicInteger handlerCalls = new AtomicInteger();

            boolean consumed = DdsClientNetwork.dispatchHello(
                    true,
                    owner::tweakOwnsFeatureClient,
                    handlerCalls::incrementAndGet
            );

            assertTrue(consumed, owner.name());
            assertEquals(1, handlerCalls.get(), owner.name());
        }
    }

    @Test
    void legacyCdaHelloIsHandledOnceButRemainsShareable() {
        AtomicInteger handlerCalls = new AtomicInteger();

        boolean consumed = DdsClientNetwork.dispatchHello(
                true,
                DdsLocalOwnershipDecision.LEGACY_COMPAT::tweakOwnsFeatureClient,
                handlerCalls::incrementAndGet
        );

        assertFalse(consumed);
        assertEquals(1, handlerCalls.get());
    }

}
