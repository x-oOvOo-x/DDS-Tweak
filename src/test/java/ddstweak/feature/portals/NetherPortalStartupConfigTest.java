package ddstweak.feature.portals;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

final class NetherPortalStartupConfigTest {
    @TempDir Path directory;

    @Test void savedEnabledSettingParticipatesInInitialModelsWithoutAnExtraReload() throws Exception {
        Path settings = directory.resolve("settings.json");
        Files.writeString(settings, "{\"Visual\":{\"netherPortalSideRendering\":true,\"endPortalSideRendering\":false}}");
        AtomicBoolean option = new AtomicBoolean(false);

        NetherPortalStartupConfig.load(settings, value -> option.set(value.getAsBoolean()));
        assertTrue(option.get(), "Initial model loading must see the persisted value");
        NetherPortalReloadGate gate = new NetherPortalReloadGate(option.get());

        // Simulate the configuration callback at the existing reload gate, without a client bootstrap.
        // 不启动游戏，在现有重载 gate 边界模拟配置变化通知。
        NetherPortalStartupConfig.load(settings, value -> {
            option.set(value.getAsBoolean());
            gate.request(option.get());
        });
        assertFalse(gate.begin(), "Startup reread must not initiate a second resource reload");

        gate.request(false);
        assertTrue(gate.begin(), "A real runtime disable still reloads models");
        gate.finish();
        gate.request(true);
        assertTrue(gate.begin(), "A real runtime enable still reloads models");
        gate.finish();
        assertFalse(gate.begin());
    }

    @Test void missingFileAndMissingKeyDoNotApplyAnySetting() throws Exception {
        Path settings = directory.resolve("settings.json");
        List<JsonElement> applied = new ArrayList<>();
        NetherPortalStartupConfig.load(settings, applied::add);
        Files.writeString(settings, "{\"Visual\":{\"endPortalSideRendering\":true},\"Tweaks\":{\"netherPortalSideRendering\":true}}");
        NetherPortalStartupConfig.load(settings, applied::add);
        Files.writeString(settings, "{\"Visual\":null}");
        NetherPortalStartupConfig.load(settings, applied::add);
        assertTrue(applied.isEmpty(), "An absent option leaves the existing default untouched");
    }

    @Test void savedDisabledSettingIsAppliedWithoutTouchingOtherOptions() throws Exception {
        Path settings = directory.resolve("settings.json");
        Files.writeString(settings, "{\"Visual\":{\"netherPortalSideRendering\":false,\"endPortalSideRendering\":true}}");
        List<JsonElement> applied = new ArrayList<>();
        NetherPortalStartupConfig.load(settings, applied::add);
        assertEquals(List.of(new JsonPrimitive(false)), applied);
        NetherPortalReloadGate gate = new NetherPortalReloadGate(applied.get(0).getAsBoolean());
        gate.request(false);
        assertFalse(gate.begin());
    }

    @Test void laterDifferentValueCanStillRequestAReload() throws Exception {
        Path settings = directory.resolve("settings.json");
        Files.writeString(settings, "{\"Visual\":{\"netherPortalSideRendering\":true}}");
        AtomicBoolean option = new AtomicBoolean(false);
        NetherPortalStartupConfig.load(settings, value -> option.set(value.getAsBoolean()));
        NetherPortalReloadGate gate = new NetherPortalReloadGate(option.get());

        Files.writeString(settings, "{\"Visual\":{\"netherPortalSideRendering\":false}}");
        NetherPortalStartupConfig.load(settings, value -> {
            option.set(value.getAsBoolean());
            gate.request(option.get());
        });
        assertFalse(option.get());
        assertTrue(gate.begin());
    }

    @Test void invalidRootIsNotSilentlyReplaced() throws Exception {
        Path settings = directory.resolve("settings.json");
        Files.writeString(settings, "[]");
        assertThrows(IllegalStateException.class,
                () -> NetherPortalStartupConfig.load(settings, value -> fail("Unexpected config application")));
        assertEquals("[]", Files.readString(settings));
    }
}
