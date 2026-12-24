package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class RedstoneInspectorWiringTest {
    private static String source(String path) throws IOException {
        return Files.readString(Path.of(path));
    }

    @Test
    void configKeybindScanAndOverlayAreAllRegistered() throws IOException {
        String config = source("src/main/java/ddstweak/config/Configs.java");
        String init = source("src/main/java/ddstweak/DDSTweakInitHandler.java");
        String screen = source("src/main/java/ddstweak/gui/DDSTweakConfigScreen.java");
        String hotkeys = source("src/main/java/ddstweak/config/Hotkeys.java");
        String callbacks = source("src/main/java/ddstweak/config/HotkeyCallbacks.java");
        String feature = source("src/main/java/ddstweak/feature/redstoneinspector/RedstoneInspectorFeature.java");
        String renderer = source("src/main/java/ddstweak/feature/redstoneinspector/RedstoneInspectorRenderer.java");
        String minecraftCompat = source("src/main/java/ddstweak/platform/minecraft/MinecraftCompat.java");
        String sharedBlockRenderer = source("src/main/java/ddstweak/core/world/overlay/WorldOverlayBlockRenderer.java");
        String soundRenderer = source("src/main/java/ddstweak/feature/blocksoundtracker/BlockSoundRenderer.java");
        String pickerBindings = source("src/main/java/ddstweak/gui/itempicker/ItemPickerConfigBindings.java");
        String pickerKind = source("src/main/java/ddstweak/gui/itempicker/ItemPickerKind.java");
        String pickerScreen = source("src/main/java/ddstweak/feature/dropconfirmation/DropConfirmationItemScreen.java");

        assertTrue(config.contains("REDSTONE_INSPECTOR=MalilibCompat.boolHotkeyed"));
        assertTrue(config.contains("REDSTONE_INSPECTOR_RANGE"));
        assertTrue(config.contains("REDSTONE_INSPECTOR_MAX_MARKERS"));
        assertTrue(config.contains("REDSTONE_INSPECTOR_INCLUDE"));
        assertTrue(config.contains("REDSTONE_INSPECTOR_EXCLUDE"));
        assertTrue(init.contains("RedstoneInspectorFeature.initialize()"));
        assertTrue(screen.contains("c.add(Configs.Visual.REDSTONE_INSPECTOR)"));
        assertTrue(screen.contains("c.add(Configs.Visual.REDSTONE_INSPECTOR_VIEW)"));
        assertTrue(screen.contains("group(parents,Configs.Visual.REDSTONE_INSPECTOR,"));
        assertTrue(screen.contains("addButton(refresh,(IButtonActionListener)(button,mouse)->RedstoneInspectorFeature.requestRescan())"));
        assertFalse(screen.contains("createRedstoneRefreshButton("));
        assertTrue(feature.contains("public static boolean requestRescan()"));
        assertTrue(source("src/main/java/ddstweak/feature/redstoneinspector/RedstoneScanJob.java")
                .contains("MAX_DISCOVERY_MATCHES, matches"));
        assertTrue(source("src/main/java/ddstweak/feature/redstoneinspector/RedstoneScanJob.java")
                .contains("LoadedBlockScanTask.nearestFirst("));
        assertTrue(config.contains("REDSTONE_INSPECTOR_MAX_MARKERS=MalilibCompat.integer"));
        assertTrue(config.contains(",128,1,512,true,VISUAL_KEY)"));
        assertTrue(screen.contains("c.add(Configs.Visual.REDSTONE_INSPECTOR_INCLUDE)"));
        assertTrue(screen.contains("c.add(Hotkeys.INSPECT_REDSTONE_TARGET)"));
        assertTrue(screen.contains("c.add(Hotkeys.RESCAN_REDSTONE)"));
        assertTrue(hotkeys.contains("RESCAN_REDSTONE"));
        assertTrue(callbacks.contains("RedstoneInspectorFeature.requestRescan()"));
        assertTrue(feature.contains("scan.snapshot(), false)"));
        assertTrue(feature.contains("selected, true)"));
        assertTrue(feature.contains("updateObservation(pos, updated)"));
        assertFalse(feature.contains("activeFilter.matches(updated.blockId(), updated.roles())"));
        assertTrue(feature.contains("VISIBLE_SNAPSHOTS.snapshot("));
        assertTrue(source("src/main/java/ddstweak/feature/redstoneinspector/RedstoneVisibleSnapshotCache.java")
                .contains("currentFilter.matches(observation.blockId(), observation.roles())"));
        assertTrue(feature.contains("MAX_QC_CHECKS_PER_TICK = 64"));
        assertTrue(feature.contains("QC_REFRESH_QUEUE.next()"));
        assertTrue(feature.contains("System.nanoTime() < deadline"));
        assertTrue(feature.contains("QC_REFRESH_BUDGET_NANOS = 500_000L"));
        assertTrue(feature.contains("lastSettings = settings;"));
        assertTrue(feature.contains("scanOrigin = playerPos.immutable();"));
        assertTrue(hotkeys.contains("INSPECT_REDSTONE_TARGET"));
        assertTrue(callbacks.contains("RedstoneInspectorFeature.inspectTarget()"));
        assertTrue(feature.contains("MinecraftCompat.overlayMessage(mc,"));
        assertTrue(feature.contains("MinecraftCompat.screen(mc)"));
        assertFalse(feature.contains("displayClientMessage("));
        assertFalse(feature.contains("mc.screen"));
        assertTrue(minecraftCompat.contains("minecraft.gui.screen()"));
        assertTrue(minecraftCompat.contains("minecraft.gui.hud.setOverlayMessage(message,false)"));
        assertTrue(minecraftCompat.contains("minecraft.gui.setOverlayMessage(message,false)"));
        assertTrue(feature.contains("WorldOverlayManager.registerLayer("));
        assertTrue(feature.contains("BlockObservationService.watch("));
        assertTrue(feature.contains("RedstoneScanJob.start("));
        assertTrue(renderer.contains("RedstoneInspectorFeature.visible()"));
        assertTrue(renderer.contains("WorldOverlayBlockRenderer.beginBatch()"));
        assertTrue(renderer.contains("batch.add(position, SOURCE_FILL, SOURCE_OUTLINE)"));
        assertFalse(renderer.contains("new ArrayList<>()"), "Marker colors must not allocate per-frame group lists");
        assertTrue(renderer.contains("case SOURCE_ACTIVE"));
        assertTrue(renderer.contains("case LOCKED"));
        assertTrue(renderer.contains("case ACTIVE"));
        assertTrue(renderer.contains("new Color4f(0.95F, 0.12F, 0.12F, 0.14F)"));
        assertFalse(renderer.contains("new Color4f(0.17F, 0.70F, 0.91F"));
        assertTrue(renderer.contains("case HOPPER_UNLOCKED"));
        assertTrue(renderer.contains("case BUD_CANDIDATE"));
        assertTrue(sharedBlockRenderer.contains("POSITION_COLOR_TRANSLUCENT_NO_DEPTH_NO_CULL"));
        assertTrue(sharedBlockRenderer.contains("renderAreaSidesBatched"));
        assertTrue(sharedBlockRenderer.contains("public static final class Batch implements AutoCloseable"));
        assertTrue(sharedBlockRenderer.contains("RenderUtils.drawBlockBoundingBoxOutlinesBatchedLinesSimple"));
        assertTrue(sharedBlockRenderer.contains("DEBUG_LINES_MASA_SIMPLE_NO_DEPTH_NO_CULL"));

        assertTrue(soundRenderer.contains("WorldOverlayBlockRenderer.beginBatch()"));
        assertTrue(soundRenderer.contains("batch.add(marker.pos(), FILL, OUTLINE)"));
        assertTrue(pickerBindings.contains("Configs.Visual.REDSTONE_INSPECTOR_INCLUDE, ItemPickerKind.BLOCK_REGISTRY"));
        assertTrue(pickerBindings.contains("Configs.Visual.REDSTONE_INSPECTOR_EXCLUDE, ItemPickerKind.BLOCK_REGISTRY"));
        assertTrue(pickerKind.contains("BLOCK_REGISTRY"));
        assertFalse(pickerKind.contains("SOUND_BLOCK"));
        assertTrue(pickerScreen.contains("ItemPickerKind.BLOCK_REGISTRY"));
        assertFalse(pickerScreen.contains("ItemPickerKind.SOUND_BLOCK"));
        assertTrue(feature.contains("RedstoneQuasiConnectivityDetector.isCandidate("));
        assertTrue(feature.contains("refreshOverlayStates(mc.level)"));
        assertFalse(renderer.contains("implements IRenderer"));
        assertFalse(feature.matches("(?s).*\\n\\s*//\\$(?!\\$).*"));
    }

    @Test
    void englishSimplifiedAndTraditionalChineseCoverControlsAndStates() throws IOException {
        String[] configNames = {
                "redstoneInspector", "redstoneInspectorView", "redstoneInspectorRange",
                "redstoneInspectorMaxMarkers", "redstoneInspectorInclude", "redstoneInspectorExclude"
        };
        for (String locale : new String[]{"en_us", "zh_cn", "zh_tw"}) {
            var json = JsonParser.parseString(source(
                    "src/main/resources/assets/dds-tweak/lang/" + locale + ".json")).getAsJsonObject();
            for (String name : configNames) {
                assertTrue(json.has("dds-tweak.config.visual.name." + name), locale + " " + name);
                assertTrue(json.has("dds-tweak.config.visual.prettyName." + name), locale + " " + name);
                assertTrue(json.has("dds-tweak.config.visual.comment." + name), locale + " " + name);
                for (String part : new String[]{"name", "prettyName", "comment"}) {
                    assertFalse(json.has("dds-tweak.config.visual." + part + "." + name.toLowerCase(Locale.ROOT)),
                            locale + " obsolete lowercase alias " + part + "." + name);
                }
            }
            assertTrue(json.has("dds-tweak.config.hotkey.name.inspectRedstoneTarget"));
            assertTrue(json.has("dds-tweak.config.hotkey.prettyName.inspectRedstoneTarget"));
            assertTrue(json.has("dds-tweak.config.hotkey.comment.inspectRedstoneTarget"));
            assertTrue(json.has("dds-tweak.list_picker.search_hint.block_registry"));
            assertTrue(json.has("dds-tweak.redstone_inspector.status.bud_candidate"));
            assertTrue(json.has("dds-tweak.redstone_inspector.inspect"));
            assertTrue(json.has("dds-tweak.redstone_inspector.rescan_button"));
            assertTrue(json.has("dds-tweak.redstone_inspector.rescan_short"));
            assertTrue(json.has("dds-tweak.config.hotkey.prettyName.rescanRedstone"));
            assertTrue(json.has("dds-tweak.config.hotkey.comment.rescanRedstone"));
            assertTrue(json.has("dds-tweak.redstone_inspector.no_state"));
            for (RedstoneScanViewMode mode : RedstoneScanViewMode.values()) {
                assertTrue(json.has("dds-tweak.redstone_inspector.mode." + mode.getStringValue()), locale);
            }
            for (RedstoneObservedStatus status : RedstoneObservedStatus.values()) {
                assertTrue(json.has("dds-tweak.redstone_inspector.status."
                        + status.name().toLowerCase(Locale.ROOT)), locale + " " + status);
            }
        }
    }
}
//#endif
