package ddstweak.feature.printerqcamute;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

final class PrinterQcaMuteContractTest {
    @Test void configurationAndOptionalMixinAreRegistered() throws Exception {
        String root="src/main/";
        String config=Files.readString(Path.of(root+"java/ddstweak/config/Configs.java"));
        String gui=Files.readString(Path.of(root+"java/ddstweak/gui/DDSTweakConfigScreen.java"));
        String mixins=Files.readString(Path.of(root+"resources/dds-tweak.mixins.json"));
        assertTrue(config.contains("disableAutomatedQcaSounds"));
        String versionGate="//#if MC >= 12111 && MC <= 260300";
        assertTrue(config.contains(versionGate));
        assertTrue(gui.contains(versionGate));
        String session=Files.readString(Path.of(root+"java/ddstweak/mixin/feature/printerqcamute/PrinterContainerSessionMixin.java"));
        assertTrue(session.contains("method=\"bindOwnedMenu\""));
        assertFalse(session.contains("bindOwnedMenu(Lnet/minecraft"));
        String plugin=Files.readString(Path.of(root+"java/ddstweak/mixin/DdsTweakMixinConfigPlugin.java"));
        assertTrue(plugin.contains("PrinterQcaSoundPolicy.supportsGameVersion(game)"));
        assertTrue(gui.contains("Configs.Tweaks.DISABLE_AUTOMATED_QCA_SOUNDS"));
        for(String name:new String[]{"PrinterContainerSessionMixin","ClientSoundPacketMixin","LocalPlayerCloseMixin"})
            assertTrue(mixins.contains("feature.printerqcamute."+name));
        for(String language:new String[]{"en_us","zh_cn","zh_tw"}) {
            String text=Files.readString(Path.of(root+"resources/assets/dds-tweak/lang/"+language+".json"));
            for(String type:new String[]{"name","prettyName","comment"})
                assertTrue(text.contains("dds-tweak.config.tweaks."+type+".disableAutomatedQcaSounds"));
        }
    }
}
