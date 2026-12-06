package ddstweak.network;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

final class FakePlayerDistanceClientContractTest {
    private static final Path ROOT=Path.of("").toAbsolutePath().resolve("src/main/java/ddstweak");
    private static String read(String path) throws IOException { return Files.readString(ROOT.resolve(path)); }

    @Test void featureUsesNegotiatedProtocolAndConnectionScopedIdentity() throws IOException {
        String client=read("integration/dds/fakeplayerdistance/FakePlayerDistanceClient.java");
        assertTrue(client.contains("//#if MC >= 12111"));
        assertTrue(client.contains("fake_player_distance_request_c2s"));
        assertTrue(client.contains("fake_player_distance_state_s2c"));
        assertTrue(client.contains("DdsClientNetwork.canTakeOverInput(REQUEST_C2S)"));
        assertTrue(client.contains("DdsClientSessionHooks.registerResetHook"));
        assertTrue(client.contains("mc.getConnection() != s.connection"));
        assertTrue(client.contains("mc.level.getEntity(s.entityId) != s.initialEntity"));
        assertTrue(client.contains("PlayerInventoryTargetType.FAKE"));
        assertTrue(client.contains("!= s.pending"));
        assertTrue(client.contains("!s.token.equals(token)"));
    }

    @Test void editorUsesImmediateEditsAndServerLimitsWithoutPausing() throws IOException {
        String screen=read("integration/dds/fakeplayerdistance/FakePlayerDistanceScreen.java");
        String client=read("integration/dds/fakeplayerdistance/FakePlayerDistanceClient.java");
        assertTrue(screen.contains("isPauseScreen() { return false; }"));
        assertTrue(screen.contains("extends AbstractSliderButton"));
        assertTrue(screen.contains("addRenderableWidget(new DistanceSlider(field))"));
        assertTrue(screen.contains("slider.sync(ready && !choosing)"));
        assertTrue(screen.contains("protected void applyValue()"));
        assertTrue(screen.contains("!session.ready() || choosing"));
        assertFalse(screen.contains("public boolean mouseDragged("));
        assertTrue(screen.contains("MinecraftCompat.shiftDown(minecraft)"));
        assertTrue(screen.contains("FakePlayerDistanceClient.close(session)"));
        assertTrue(client.contains("s.pending != 0"));
        assertTrue(client.contains("Math.min(lc, ls)"));
        assertTrue(client.contains("Math.min(sc, ss)"));
        assertTrue(client.contains("native_unverified"));
    }
    @Test void previewIsRegisteredIndependentlyOfEditor() throws IOException {
        String preview = read("integration/dds/fakeplayerdistance/FakePlayerDistancePreview.java");
        String hotkeys = read("config/Hotkeys.java");
        String config = read("gui/DDSTweakConfigScreen.java");
        assertTrue(preview.contains("fake_player_distance_preview_c2s"));
        assertTrue(preview.contains("fake_player_distance_preview_s2c"));
        assertFalse(preview.contains("FakePlayerDistanceScreen"));
        assertTrue(hotkeys.contains("fakePlayerRangePreview"));
        assertTrue(config.contains("Hotkeys.FAKE_PLAYER_RANGE_PREVIEW"));
        for (String language : new String[]{"en_us", "zh_cn", "zh_tw"}) {
            String json = Files.readString(ROOT.getParent().getParent().resolve("resources/assets/dds-tweak/lang/" + language + ".json"));
            for (String field : new String[]{"name", "prettyName", "comment"})
                assertTrue(json.contains("dds-tweak.config.hotkey." + field + ".fakePlayerRangePreview"));
        }
    }
    @Test void previewUsesNativeContributionWithBackwardCompatibleFallback() throws IOException {
        String preview = read("integration/dds/fakeplayerdistance/FakePlayerDistancePreview.java");
        String client = read("integration/dds/fakeplayerdistance/FakePlayerDistanceClient.java");
        assertTrue(preview.contains("MinecraftCompat.intOr(data, \"loading_preview\","));
        assertTrue(preview.contains("MinecraftCompat.intOr(data, \"loading_effective\", -1)"));
        assertTrue(client.contains("MinecraftCompat.intOr(data, \"loading_preview\", received.loadingEffective())"));
        assertTrue(preview.contains("FakePlayerDistanceRange.validRadius(radius)"));
        assertTrue(client.contains("max != 32"));
    }
    @Test void directoryIsOptionalAndSwitchUsesFreshServerOpen() throws IOException {
        String client = read("integration/dds/fakeplayerdistance/FakePlayerDistanceClient.java");
        String directory = read("integration/dds/fakeplayerdistance/FakePlayerDistanceDirectory.java");
        assertTrue(client.contains("fake_player_distance_directory_s2c"));
        assertTrue(client.contains("DdsClientNetwork.registerS2CHandler(DIRECTORY_S2C"));
        assertTrue(client.contains("send(next, new Edit(\"open\", 0))"));
        assertTrue(directory.contains("nonce != request"));
        assertTrue(directory.contains("++next != pages"));
    }
}
