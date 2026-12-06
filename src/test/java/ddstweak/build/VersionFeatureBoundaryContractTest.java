package ddstweak.build;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

final class VersionFeatureBoundaryContractTest {
    @Test void versionGatedSoundAndRestockUseSharedArtifactBoundaryContract() throws Exception {
        JsonArray features = JsonParser.parseString(
                Files.readString(Path.of("config/version-capability-boundaries.json"))
        ).getAsJsonObject().getAsJsonArray("features");
        check(features, "blockSoundTracker", "Visual", "blockSoundTracker",
                "ddstweak/feature/blocksoundtracker/", "ddstweak/mixin/feature/blocksoundtracker/", null);
        check(features, "netherPortalSideRendering", "Visual", "netherPortalSideRendering",
                "ddstweak/feature/portals/", "ddstweak/mixin/feature/portals/",
                "feature.portals.NetherPortalSideCullingMixin");
        check(features, "endPortalSideRendering", "Visual", "endPortalSideRendering",
                "ddstweak/feature/portals/", "ddstweak/mixin/feature/portals/",
                "feature.portals.EndPortalSideRenderingMixin");
        check(features, "shulkerRestock", "Tweaks", "shulkerRestockEnabled",
                "ddstweak/feature/shulkerrestock/", null, null);
        check(features, "tabFakePlayersLast", "Visual", "tabFakePlayersLast",
                "ddstweak/feature/tabgroups/", "ddstweak/mixin/feature/tabgroups/", null);
        check(features, "cameraPlayerSelector", "Tweaks", "cameraPlayerSelector",
                "ddstweak/feature/cameraplayerselector/", null, null);
        check(features, "litematicaReplacePreserveState", "Tweaks", "litematicaReplacePreserveState",
                "ddstweak/feature/litematicareplace/", "ddstweak/mixin/integration/litematica/", null);
        String build = Files.readString(Path.of("common.gradle"));
        assertTrue(build.contains("unavailableJavaPrefixes.each"), "Exclude unavailable source classes");
        assertTrue(build.contains("feature.mixins"), "Exclude unavailable Mixin registrations");
        String rootBuild = Files.readString(Path.of("build.gradle"));
        assertTrue(rootBuild.contains("feature.configKeys"), "Check every config key in a multi-option feature boundary");
        assertTrue(rootBuild.contains("mismatchedConfigKeys"), "Verify every config key individually in final JARs");
        assertTrue(rootBuild.contains("feature.artifactStringChecks"), "Verify hotkey, GUI and initializer references in final JARs");
        assertTrue(rootBuild.contains("mismatchedStrings"), "Verify each artifact reference is present only on supported targets");
        assertFalse(build.contains("if (mcVersion < 1_21_11) unavailable.add('feature.blocksoundtracker"),
                "Sound tracker should use the canonical boundary table, not a parallel condition");
    }


    @Test void restockControlsAreVisibleAcrossAllActiveMinecraftVersions() throws Exception {
        JsonObject capabilities = JsonParser.parseString(
                Files.readString(Path.of("config/version-capability-boundaries.json"))
        ).getAsJsonObject();
        JsonObject restock = null;
        for (var entry : capabilities.getAsJsonArray("features")) {
            JsonObject feature = entry.getAsJsonObject();
            if ("shulkerRestock".equals(feature.get("id").getAsString())) restock = feature;
        }
        assertNotNull(restock);
        int minimum = restock.get("minMcVersionCode").getAsInt();

        JsonArray active = JsonParser.parseString(
                Files.readString(Path.of("settings.json"))
        ).getAsJsonObject().getAsJsonArray("activeVersions");
        assertTrue(active.size() > 0);
        boolean includes12101 = false;
        for (var value : active) {
            String version = value.getAsString();
            String[] numbers = version.split("\\.");
            int code = Integer.parseInt(numbers[0]) * 10000 + Integer.parseInt(numbers[1]) * 100
                    + (numbers.length > 2 ? Integer.parseInt(numbers[2]) : 0);
            assertTrue(code >= minimum, "Unsupported active version: " + version);
            if (code == 12101) includes12101 = true;
        }
        assertTrue(includes12101, "The reported 1.21.1 regression must remain covered");

        String configs = Files.readString(Path.of("src/main/java/ddstweak/config/Configs.java"));
        String screen = Files.readString(Path.of("src/main/java/ddstweak/gui/DDSTweakConfigScreen.java"));
        String[] options = {
                "SHULKER_RESTOCK_ENABLED", "SHULKER_RESTOCK_MODE", "SHULKER_RESTOCK_WHITELIST",
                "SHULKER_RESTOCK_BLACKLIST", "SHULKER_RESTOCK_THRESHOLD"
        };
        String featureRows = screen.substring(screen.indexOf("c.add(Configs.Tweaks.AUTO_EAT_FOOD_BLACKLIST);"),
                screen.indexOf("c.add(Configs.Tweaks.CONFIRM_ITEM_DROP);"));
        String parentRows = screen.substring(screen.indexOf("group(parents,Configs.Tweaks.AUTO_LOG_CLEANUP,"),
                screen.indexOf("group(parents,Configs.Tweaks.SHOW_ORIGINAL_CONFIG_NAME,"));
        for (String option : options) {
            assertTrue(configs.contains("public static final Config"), "Config definition exists");
            assertTrue(configs.contains("SHULKER_RESTOCK_ENABLED,SHULKER_RESTOCK_MODE,SHULKER_RESTOCK_WHITELIST,SHULKER_RESTOCK_BLACKLIST,SHULKER_RESTOCK_THRESHOLD,"),
                    "Every restock setting must be saved in Tweaks.OPTIONS");
            assertTrue(featureRows.contains("c.add(Configs.Tweaks." + option + ");"), option + " missing from Features tab");
            assertTrue(parentRows.contains("Configs.Tweaks." + option), option + " missing from disclosure group");
        }
        assertFalse(featureRows.contains("//#if"), "No version gate may hide supported restock settings");
        assertFalse(parentRows.contains("//#if"), "No version gate may remove restock disclosure grouping");

        String label = screen.substring(screen.indexOf("protected final void captureOriginalName("),
                screen.indexOf("if(!statusRow&&!ConfigRowGrouping.showOriginalName"));
        assertTrue(label.contains("boolean statusRow=config==Configs.Tweaks.SHULKER_RESTOCK_ENABLED;"));
        assertFalse(label.contains("//#if"), "Restock status row must work on legacy versions");
        String statusRender = screen.substring(screen.indexOf("String secondary=enabled?"),
                screen.indexOf("boolean show=!secondary.isEmpty();"));
        assertTrue(statusRender.contains("secondary=restockStatusText();"));
        assertFalse(statusRender.contains("//#if"), "Server-authority status must be visible on legacy versions");
        assertTrue(screen.contains("private static String restockStatusText()"));
        String init = Files.readString(Path.of("src/main/java/ddstweak/integration/dds/DdsIntegrationBootstrap.java"));
        assertTrue(init.contains("ShulkerRestockClientNetwork.initialize();"));
    }

    private static void check(JsonArray features, String id, String owner, String key,
                              String implementation, String mixinPackage, String expectedMixin) {
        JsonObject found = null;
        for (var feature : features) {
            JsonObject value = feature.getAsJsonObject();
            if (id.equals(value.get("id").getAsString())) {
                assertNull(found, "Duplicate feature ID " + id);
                found = value;
            }
        }
        assertNotNull(found, "Missing feature boundary " + id);
        boolean portal = id.equals("netherPortalSideRendering") || id.equals("endPortalSideRendering");
        boolean camera = id.equals("cameraPlayerSelector");
        int minCode = camera ? 11601 : "shulkerRestock".equals(id) || portal ? 11404 : 12111;
        String minVersion = camera ? "1.16.1" : "shulkerRestock".equals(id) || portal ? "1.14.4" : "1.21.11";
        assertEquals(minCode, found.get("minMcVersionCode").getAsInt(), id);
        assertEquals(minVersion, found.get("minMinecraft").getAsString(), id);
        assertEquals(owner, found.get("configOwner").getAsString(), id);
        assertEquals(key, found.get("configKey").getAsString(), id);
        if (camera) assertEquals("[\"cameraPlayerSelector\",\"cameraShowPlayerNames\"]", found.getAsJsonArray("configKeys").toString());
        String javaPrefixes = found.getAsJsonArray("javaPrefixes").toString();
        assertTrue(javaPrefixes.contains(implementation), id);
        if (mixinPackage != null) assertTrue(javaPrefixes.contains(mixinPackage), id);
        if (expectedMixin != null) {
            JsonArray mixins = found.getAsJsonArray("mixins");
            assertEquals(1, mixins.size(), id);
            assertEquals(expectedMixin, mixins.get(0).getAsString(), id);
        }
        if (id.equals("blockSoundTracker"))
            assertTrue(found.getAsJsonArray("mixins").toString()
                    .contains("feature.blocksoundtracker.ClientLevelEventMixin"), id);
    }


    @Test void cameraSelectorConfigHotkeyAndGuiShareTheCdaCapabilityBoundary() throws Exception {
        String configs = Files.readString(Path.of("src/main/java/ddstweak/config/Configs.java"));
        String hotkeys = Files.readString(Path.of("src/main/java/ddstweak/config/Hotkeys.java"));
        String entry = Files.readString(Path.of("src/main/java/ddstweak/DDSTweak.java"));
        String screen = Files.readString(Path.of("src/main/java/ddstweak/gui/DDSTweakConfigScreen.java"));
        // Ignore checkout line endings and indentation, not version boundaries.
        configs = normalizedLines(configs);
        hotkeys = normalizedLines(hotkeys);
        entry = normalizedLines(entry);
        screen = normalizedLines(screen);
        String boundary = "//#if MC >= 11601";

        assertTrue(configs.contains(boundary + "\npublic static final ConfigBoolean CAMERA_PLAYER_SELECTOR="));
        assertTrue(configs.contains("CAMERA_PLAYER_SELECTOR,CAMERA_SHOW_PLAYER_NAMES,\n//#endif"));
        assertTrue(hotkeys.contains(boundary + "\npublic static final ConfigHotkey CAMERA_PLAYER_SELECTOR="));
        assertTrue(hotkeys.contains(boundary + "\nCAMERA_PLAYER_SELECTOR,\n//#endif"));
        assertTrue(entry.contains(boundary + "\nimport ddstweak.feature.cameraplayerselector.CameraPlayerSelectorFeature;\n//#endif"));
        assertTrue(entry.contains(boundary + "\nCameraPlayerSelectorFeature.initialize();\n//#endif"));
        assertTrue(screen.contains(boundary + "\nc.add(Configs.Tweaks.CAMERA_PLAYER_SELECTOR);"));
        assertTrue(screen.contains(boundary + "\ngroup(parents,Configs.Tweaks.CAMERA_PLAYER_SELECTOR,Hotkeys.CAMERA_PLAYER_SELECTOR,Configs.Tweaks.CAMERA_SHOW_PLAYER_NAMES);\n//#endif"));

        JsonObject camera = null;
        JsonArray features = JsonParser.parseString(Files.readString(Path.of("config/version-capability-boundaries.json")))
                .getAsJsonObject().getAsJsonArray("features");
        for (var value : features) {
            JsonObject feature = value.getAsJsonObject();
            if ("cameraPlayerSelector".equals(feature.get("id").getAsString())) camera = feature;
        }
        assertNotNull(camera);
        assertEquals(3, camera.getAsJsonArray("artifactStringChecks").size());
    }

    private static String normalizedLines(String source) {
        return String.join("\n", source.lines().map(String::strip).toList());
    }
}
