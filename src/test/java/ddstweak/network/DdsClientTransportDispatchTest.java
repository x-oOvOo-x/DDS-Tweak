package ddstweak.network;

import ddstweak.network.ownership.DdsLocalOwnershipDecision;
import ddstweak.network.transport.DdsClientTransport;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

final class DdsClientTransportDispatchTest {
    @Test
    void unsupportedLocalCdaPayloadIsRejectedBeforeHelloHandler() {
        Object wirePayload = new CdaPayloadEnvelope(DdsProtocol.HELLO_S2C, new CompoundTag());
        DdsLocalOwnershipDecision ownership =
                DdsLocalOwnershipDecision.fromMetadata(2, "tweak", "DDS_PAYLOAD_CODEC");

        assertEquals(DdsLocalOwnershipDecision.UNSUPPORTED_LOCAL_DDS, ownership);
        assertFalse(wirePayload instanceof DdsProtocol.Payload);
        assertNull(DdsWirePayloadBridge.inbound(ownership, wirePayload));

        DdsClientTransport transport = new DdsClientTransport() {
            @Override
            public boolean send(ClientPacketListener connection, String packetId, CompoundTag data) {
                return false;
            }

            @Override
            public DdsProtocol.Payload decode(Object payload) {
                return DdsWirePayloadBridge.inbound(ownership, payload);
            }
        };

        AtomicInteger networkHandlerCalls = new AtomicInteger();
        AtomicInteger helloStateUpdates = new AtomicInteger();
        boolean consumed = transport.dispatchInbound(new Object(), wirePayload, (source, payload) -> {
            networkHandlerCalls.incrementAndGet();
            return DdsClientNetwork.dispatchHello(
                    true, ownership::tweakOwnsFeatureClient, helloStateUpdates::incrementAndGet
            );
        });

        assertFalse(consumed);
        assertEquals(0, networkHandlerCalls.get());
        assertEquals(0, helloStateUpdates.get());
    }

    // Keep the CDA envelope type local to this test so it cannot make CDA appear
    // installed to other tests through the shared test classloader.
    private static final class CdaPayloadEnvelope {
        private final String packetId;
        private final CompoundTag data;

        private CdaPayloadEnvelope(String packetId, CompoundTag data) {
            this.packetId = packetId;
            this.data = data;
        }
    }
}
