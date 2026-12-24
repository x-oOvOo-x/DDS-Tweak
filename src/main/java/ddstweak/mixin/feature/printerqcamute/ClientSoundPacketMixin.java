package ddstweak.mixin.feature.printerqcamute;
//#if MC >= 12111 && MC <= 260300

import ddstweak.feature.printerqcamute.PrinterQcaMute;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientSoundPacketMixin {
    @Inject(method="handleOpenScreen",at=@At("HEAD"))
    private void ddstweak$newMenu(ClientboundOpenScreenPacket packet,CallbackInfo ci) {
        PrinterQcaMute.newMenu((ClientPacketListener)(Object)this);
    }

    @Inject(method="handleSoundEvent",at=@At("HEAD"),cancellable=true)
    private void ddstweak$muteAutomaticQca(ClientboundSoundPacket packet,CallbackInfo ci) {
        if (PrinterQcaMute.suppress((ClientPacketListener)(Object)this,packet)) ci.cancel();
    }
}
//#else
//$$ public final class ClientSoundPacketMixin {}
//#endif
