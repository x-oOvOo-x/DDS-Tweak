package ddstweak.feature.printerqcamute;
//#if MC >= 12111 && MC <= 260300

import ddstweak.config.Configs;
import ddstweak.network.DdsClientSessionHooks;
import ddstweak.platform.minecraft.MinecraftCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.MenuType;

/** Client-only filter: prefer an audible false negative to suppressing an unrelated sound. */
public final class PrinterQcaMute {
    private static final PrinterQcaSoundPolicy POLICY=new PrinterQcaSoundPolicy();
    private static Object connection,player,level;
    static { DdsClientSessionHooks.registerConnectionResetHook(PrinterQcaMute::reset); }
    private PrinterQcaMute() {}

    private static boolean scope(Minecraft mc) {
        if (!mc.isSameThread()) return false;
        if (mc.player==null || mc.level==null || mc.getConnection()==null
                || !Configs.Tweaks.DISABLE_AUTOMATED_QCA_SOUNDS.getBooleanValue()) {
            reset();
            return false;
        }
        if (connection!=mc.getConnection() || player!=mc.player || level!=mc.level) {
            reset();
            connection=mc.getConnection();
            player=mc.player;
            level=mc.level;
        }
        return true;
    }

    public static synchronized void confirmedSession(Object session) {
        Minecraft mc=Minecraft.getInstance();
        if (!scope(mc) || !PrinterQcaSoundPolicy.isClickMode(session)) return;
        LocalPlayer p=mc.player;
        var menu=p.containerMenu;
        if (menu==p.inventoryMenu || (menu.getType()!=MenuType.SHULKER_BOX
                && menu.getType()!=MenuType.GENERIC_9x3)) return;
        POLICY.opened(menu,p.getX(),p.getY(),p.getZ(),System.nanoTime());
    }

    public static synchronized void newMenu(ClientPacketListener listener) {
        Minecraft mc=Minecraft.getInstance();
        if (mc.isSameThread() && mc.getConnection()==listener) POLICY.reset();
    }

    public static synchronized void closing(LocalPlayer p) {
        Minecraft mc=Minecraft.getInstance();
        if (!scope(mc) || p!=mc.player) return;
        POLICY.closing(p.containerMenu,MinecraftCompat.screen(mc)==null,
                p.getX(),p.getY(),p.getZ(),System.nanoTime());
    }

    public static synchronized boolean suppress(ClientPacketListener listener, ClientboundSoundPacket packet) {
        Minecraft mc=Minecraft.getInstance();
        if (!scope(mc) || mc.getConnection()!=listener) return false;
        if (packet.getSource()!=SoundSource.BLOCKS || packet.getVolume()!=0.5F || packet.getPitch()!=1.0F
                || packet.getSound().kind()!=Holder.Kind.DIRECT) return false;
        var sound=packet.getSound().value();
        boolean open=sound.equals(SoundEvents.SHULKER_BOX_OPEN);
        if (!open && !sound.equals(SoundEvents.SHULKER_BOX_CLOSE)) return false;
        return POLICY.consume(open,packet.getX(),packet.getY(),packet.getZ(),System.nanoTime());
    }

    private static synchronized void reset() {
        POLICY.reset();
        connection=null;
        player=null;
        level=null;
    }
}
//#else
//$$ public final class PrinterQcaMute {}
//#endif
