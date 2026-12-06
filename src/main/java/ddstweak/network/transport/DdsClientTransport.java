package ddstweak.network.transport;

import ddstweak.network.DdsProtocol;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.nbt.CompoundTag;

import java.util.function.BiPredicate;

/**
 * Version-specific DDS client wire transport.
 *
 * Feature code must use DdsClientNetwork rather than depending on concrete
 * Minecraft custom-payload packet classes.
 * 隔离不同版本的数据包实现与功能处理器。
 */
public interface DdsClientTransport {
    boolean send(ClientPacketListener connection, String packetId, CompoundTag data);

    /** Decodes either a modern CustomPacketPayload or a legacy packet envelope. */
    DdsProtocol.Payload decode(Object wirePayload);

    /**
     * Decodes and dispatches only payloads accepted by the active wire transport.
     * Rejected or foreign payloads never reach the feature handler.
     */
    default boolean dispatchInbound(Object source, Object wirePayload,
                                    BiPredicate<Object, DdsProtocol.Payload> handler) {
        DdsProtocol.Payload payload = decode(wirePayload);
        return payload != null && handler.test(source, payload);
    }
}
