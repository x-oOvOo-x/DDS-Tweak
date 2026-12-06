package ddstweak.mixin.integration.litematica;

import ddstweak.feature.litematicareplace.runtime.ReplacementFeedback;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientPacketListener.class, priority = 900)
public abstract class ClientPacketListenerMixin {
    @Inject(method = "sendCommand", at = @At("HEAD"))
    private void ddstweak$observeCommand(String command, CallbackInfo ci) {
        ReplacementFeedback.outgoing((ClientPacketListener) (Object) this, command);
    }

    // After vanilla's thread check, before adding the system message to chat.
    // 原版线程检查之后、系统消息进入聊天栏之前。
    @Inject(method = "handleSystemChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/chat/ChatListener;handleSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"),
            cancellable = true)
    private void ddstweak$filterReplacementFeedback(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        if (!packet.overlay() && ReplacementFeedback.incoming((ClientPacketListener) (Object) this, packet.content())) {
            ci.cancel();
        }
    }
}
