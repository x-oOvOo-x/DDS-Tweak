package ddstweak.build;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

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
        check(features, "materialSupply", "Tweaks", "schematicMaterialSupplyEnabled",
                "ddstweak/feature/materialsupply/", "ddstweak/mixin/feature/materialsupply/", null);
        check(features, "materialSupply", "Tweaks", "schematicMaterialSupplyEnabled",
                "ddstweak/integration/dds/schematicinventory/", null, null);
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


    @Test void schematicReplacementAndSmsHaveIndependentMixinPackages() throws Exception {
        JsonArray features = JsonParser.parseString(
                Files.readString(Path.of("config/version-capability-boundaries.json"))
        ).getAsJsonObject().getAsJsonArray("features");
        JsonObject replacement = null;
        for (var entry : features) {
            JsonObject feature = entry.getAsJsonObject();
            if ("litematicaReplacePreserveState".equals(feature.get("id").getAsString())) replacement = feature;
        }
        assertNotNull(replacement);
        Path javaRoot = Path.of("src/main/java");
        for (var prefix : replacement.getAsJsonArray("javaPrefixes")) {
            assertTrue(Files.isDirectory(javaRoot.resolve(prefix.getAsString())), "Capability prefixes must be directories");
        }
        String mixins = Files.readString(Path.of("src/main/resources/dds-tweak.mixins.json"));
        for (String name : new String[]{"EasyPlaceMaterialSupplyMixin", "WorldUtilsMaterialSupplyMixin"}) {
            String smsPath = "ddstweak/mixin/integration/litematicasms/" + name + ".java";
            assertTrue(Files.isRegularFile(javaRoot.resolve(smsPath)));
            assertFalse(Files.exists(javaRoot.resolve("ddstweak/mixin/integration/litematica/" + name + ".java")));
            for (var prefix : replacement.getAsJsonArray("javaPrefixes")) {
                assertFalse(smsPath.startsWith(prefix.getAsString()), "SMS must not share the replacement capability boundary");
            }
            assertTrue(mixins.contains("\"integration.litematicasms." + name + "\""));
            assertFalse(replacement.getAsJsonArray("mixins").toString().contains(name));
        }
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
        String lastRestockRow = "c.add(Configs.Tweaks.SHULKER_RESTOCK_THRESHOLD);";
        String lastRestockChild = "Configs.Tweaks.SHULKER_RESTOCK_THRESHOLD);";
        int rowsStart = screen.indexOf("c.add(Configs.Tweaks.SHULKER_RESTOCK_ENABLED);");
        int rowsEnd = screen.indexOf(lastRestockRow, rowsStart);
        int parentsStart = screen.indexOf("group(parents,Configs.Tweaks.AUTO_LOG_CLEANUP,");
        int parentsEnd = screen.indexOf(lastRestockChild, parentsStart);
        assertTrue(rowsStart >= 0 && rowsEnd > rowsStart);
        assertTrue(parentsStart >= 0 && parentsEnd > parentsStart);
        String integrationRows = screen.substring(rowsStart, rowsEnd + lastRestockRow.length());
        String parentRows = screen.substring(parentsStart, parentsEnd + lastRestockChild.length());
        for (String option : options) {
            assertTrue(configs.contains("public static final Config"), "Config definition exists");
            assertTrue(configs.contains("SHULKER_RESTOCK_ENABLED,SHULKER_RESTOCK_MODE,SHULKER_RESTOCK_WHITELIST,SHULKER_RESTOCK_BLACKLIST,SHULKER_RESTOCK_THRESHOLD,"),
                    "Every restock setting must be saved in Tweaks.OPTIONS");
            assertTrue(integrationRows.contains("c.add(Configs.Tweaks." + option + ");"), option + " missing from Integrations tab");
            assertTrue(parentRows.contains("Configs.Tweaks." + option), option + " missing from disclosure group");
        }
        assertFalse(integrationRows.contains("//#if"), "No version gate may hide supported restock settings");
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
        // The adjacent warehouse feature has its own version gate, not the personal restock gate.
        String normalized = normalizedLines(screen);
        assertTrue(normalized.contains("//#if MC >= 12111\nc.add(Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED);"));
        assertTrue(normalized.contains(lastRestockChild + "\n//#if MC >= 12111\ngroup(parents,Configs.Tweaks.SCHEMATIC_SUPPLY_ENABLED,"));
        assertTrue(normalizedLines(init).contains("ShulkerRestockClientNetwork.initialize();\n//#if MC >= 12111\nMaterialSupplyProfileClient.initialize();"));
        assertTrue(normalizedLines(init).contains("SchematicInventoryData.initialize();\nMaterialSupplySmsClient.initialize();\nInventoryQueryClient.initialize();\n//#endif"));
        String mixinConfig = Files.readString(Path.of("src/main/resources/dds-tweak.mixins.json"));
        assertTrue(mixinConfig.contains("\"integration.schematicinventory.AbstractContainerMenuAccessor\""));
        JsonObject materialSupplyBoundary = null;
        for (var entry : capabilities.getAsJsonArray("features")) {
            JsonObject feature = entry.getAsJsonObject();
            if ("materialSupply".equals(feature.get("id").getAsString())) materialSupplyBoundary = feature;
        }
        assertNotNull(materialSupplyBoundary);
        assertTrue(materialSupplyBoundary.getAsJsonArray("javaPrefixes").toString()
                .contains("ddstweak/mixin/integration/schematicinventory/"));
    }

    @Test void schematicInventoryMixinRegistrationsShareMaterialSupplyBoundary() throws Exception {
        JsonArray features = JsonParser.parseString(
                Files.readString(Path.of("config/version-capability-boundaries.json"))
        ).getAsJsonObject().getAsJsonArray("features");
        JsonObject materialSupply = null;
        for (var entry : features) {
            JsonObject feature = entry.getAsJsonObject();
            if ("materialSupply".equals(feature.get("id").getAsString())) materialSupply = feature;
        }
        assertNotNull(materialSupply);
        String prefix = "integration.schematicinventory.";
        Set<String> bounded = new HashSet<>();
        for (var entry : materialSupply.getAsJsonArray("mixins")) {
            String mixin = entry.getAsString();
            if (mixin.startsWith(prefix)) {
                assertTrue(bounded.add(mixin), "Duplicate capability Mixin: " + mixin);
            }
        }

        JsonArray client = JsonParser.parseString(
                Files.readString(Path.of("src/main/resources/dds-tweak.mixins.json"))
        ).getAsJsonObject().getAsJsonArray("client");
        Set<String> registered = new HashSet<>();
        for (var entry : client) {
            String mixin = entry.getAsString();
            if (mixin.startsWith(prefix)) {
                assertTrue(registered.add(mixin), "Duplicate registered Mixin: " + mixin);
            }
        }
        assertTrue(registered.contains("integration.schematicinventory.MiniHudMaterialHighlightMixin"));
        assertEquals(registered, bounded, "Every registered schematic inventory Mixin must share the package boundary");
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
