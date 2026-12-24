package ddstweak.feature;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

final class BlockSoundVisualContractTest {
    private static String source(String path) throws IOException {
        return Files.readString(Path.of(path));
    }

    @Test void soundAndRedstoneUseIndependentLayersWithSharedThroughWallGeometry() throws IOException {
        String rail = source("src/main/java/ddstweak/feature/railpowerguide/RailPowerGuideRenderer.java");
        String sound = source("src/main/java/ddstweak/feature/blocksoundtracker/BlockSoundRenderer.java");
        String soundFeature = source("src/main/java/ddstweak/feature/blocksoundtracker/BlockSoundTracker.java");
        String redstone = source("src/main/java/ddstweak/feature/redstoneinspector/RedstoneInspectorRenderer.java");
        String redstoneFeature = source("src/main/java/ddstweak/feature/redstoneinspector/RedstoneInspectorFeature.java");
        String shared = source("src/main/java/ddstweak/core/world/overlay/WorldOverlayBlockRenderer.java");

        assertTrue(rail.contains("0.003F,4.0F,OUTLINE,false"));
        assertTrue(sound.contains("new Color4f(0.659F, 0.333F, 0.969F, 0.90F)"));
        assertTrue(sound.contains("new Color4f(0.659F, 0.333F, 0.969F, 0.14F)"));
        assertTrue(sound.contains("WorldOverlayBlockRenderer.beginBatch()"));
        assertTrue(sound.contains("batch.add(marker.pos(), FILL, OUTLINE)"));
        assertTrue(redstone.contains("WorldOverlayBlockRenderer.beginBatch()"));
        assertTrue(redstone.contains("batch.add(position, SOURCE_FILL, SOURCE_OUTLINE)"));
        assertTrue(shared.contains("RenderUtils.drawBlockBoundingBoxOutlinesBatchedLinesSimple("));
        assertFalse(shared.contains("RenderUtils.renderBlockOutline("));
        assertTrue(soundFeature.contains("WorldOverlayManager.registerLayer(\"ddstweak:block_sound_tracker\", 100, BlockSoundRenderer::render)"));
        assertTrue(redstoneFeature.contains("WorldOverlayManager.registerLayer(\"ddstweak:redstone_inspector\", 200, RedstoneInspectorRenderer::render)"));
        assertFalse(sound.contains("marker.confirmed()"),
                "Sound markers must not differ visually based on inferred source certainty");
        assertFalse(sound.contains("implements IRenderer"), "WorldOverlayManager owns the render callback");
    }

    @Test void sharedFacesUseExplicitNoDepthPipelineInsteadOfSortingFlag() throws IOException {
        String shared = source("src/main/java/ddstweak/core/world/overlay/WorldOverlayBlockRenderer.java");
        assertTrue(shared.contains("MaLiLibPipelines.POSITION_COLOR_TRANSLUCENT_NO_DEPTH_NO_CULL"));
        assertTrue(shared.contains("RenderUtils.renderAreaSidesBatched(pos, pos, fill, 0.002, fillContext.getBuilder())"));
        assertTrue(shared.contains("context.draw(false)"));
        assertTrue(shared.contains("MaLiLibPipelines.DEBUG_LINES_MASA_SIMPLE_NO_DEPTH_NO_CULL"));
        assertTrue(shared.contains("public static final class Batch implements AutoCloseable"));
        assertTrue(shared.contains("outlineContext.getBuilder()"));
        assertTrue(shared.contains("//#elseif MC >= 260200"));
        assertTrue(shared.contains("//#if MC >= 260400"));
        assertTrue(shared.contains("MaLiLibPipelines.POSITION_COLOR_TRANSLUCENT_NO_DEPTH, 0)"));
        assertTrue(shared.contains("MaLiLibPipelines.DEBUG_LINES_TRANSLUCENT_NO_DEPTH, 0)"));
        assertFalse(shared.contains("RenderUtils.renderAreaSides(pos, pos,"),
                "Non-batched rendering enables depth testing, losing through-wall fill");
        assertFalse(shared.contains("//$ "));
        assertFalse(shared.matches("(?s).*\\n\\s*//\\$(?!\\$).*"),
                "All ReplayMod preprocessor lines must use the two-dollar marker");
    }

    @Test void thereIsNoThroughWallsSettingAndTheMainTipIsConcise() throws IOException {
        String config = source("src/main/java/ddstweak/config/Configs.java");
        String screen = source("src/main/java/ddstweak/gui/DDSTweakConfigScreen.java");
        assertFalse(config.contains("BLOCK_SOUND_THROUGH_WALLS"));
        assertFalse(screen.contains("BLOCK_SOUND_THROUGH_WALLS"));

        for (String locale : new String[]{"en_us", "zh_cn", "zh_tw"}) {
            String lang = source("src/main/resources/assets/dds-tweak/lang/" + locale + ".json");
            assertFalse(lang.contains("blockSoundThroughWalls"), locale);
            assertFalse(lang.contains("blocksoundthroughwalls"), locale);
            var json = com.google.gson.JsonParser.parseString(lang).getAsJsonObject();
            String canonical = json.get("dds-tweak.config.visual.comment.blockSoundTracker").getAsString();
            String alias = json.get("dds-tweak.config.visual.comment.blocksoundtracker").getAsString();
            assertEquals(canonical, alias, "Legacy alias must retain the same meaning");
            assertFalse(canonical.isBlank());
            assertTrue(canonical.codePointCount(0, canonical.length()) <= (locale.equals("en_us") ? 80 : 40),
                    locale + ": block sound tip is too long");
        }
    }
}
