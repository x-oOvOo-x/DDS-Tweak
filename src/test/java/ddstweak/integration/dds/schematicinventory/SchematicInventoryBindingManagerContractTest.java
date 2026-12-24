package ddstweak.integration.dds.schematicinventory;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SchematicInventoryBindingManagerContractTest {
    private static final Set<String> REQUIRED = Set.of(
            "dds-tweak.schematic_inventory.manager.title",
            "dds-tweak.schematic_inventory.manager.subtitle",
            "dds-tweak.schematic_inventory.manager.placements",
            "dds-tweak.schematic_inventory.manager.empty_placements",
            "dds-tweak.schematic_inventory.manager.areas",
            "dds-tweak.schematic_inventory.manager.empty_areas",
            "dds-tweak.schematic_inventory.manager.auto_hint",
            "dds-tweak.schematic_inventory.manager.manual_hint",
            "dds-tweak.schematic_inventory.manager.none_hint",
            "dds-tweak.schematic_inventory.manager.selected",
            "dds-tweak.schematic_inventory.manager.not_selected",
            "dds-tweak.schematic_inventory.manager.status_ready",
            "dds-tweak.schematic_inventory.manager.status_unbound",
            "dds-tweak.schematic_inventory.manager.status_ambiguous",
            "dds-tweak.schematic_inventory.manager.status_disabled",
            "dds-tweak.schematic_inventory.manager.status_invalid",
            "dds-tweak.schematic_inventory.manager.status_none",
            "dds-tweak.schematic_inventory.manager.no_pending",
            "dds-tweak.schematic_inventory.manager.match_result",
            "dds-tweak.schematic_inventory.manager.pending",
            "dds-tweak.schematic_inventory.manager.saved",
            "dds-tweak.schematic_inventory.manager.apply_all",
            "dds-tweak.schematic_inventory.manager.session_unavailable",
            "dds-tweak.schematic_inventory.manager.catalog_unavailable",
            "dds-tweak.schematic_inventory.manager.empty_manual",
            "dds-tweak.schematic_inventory.manager.limit_reached",
            "dds-tweak.schematic_inventory.manager.placement_changed",
            "dds-tweak.schematic_inventory.manager.session_only",
            "dds-tweak.schematic_inventory.manager.pending_mark",
            "dds-tweak.schematic_inventory.manager.auto_detail",
            "dds-tweak.schematic_inventory.manager.manual_detail",
            "dds-tweak.schematic_inventory.manager.none_detail",
            "dds-tweak.schematic_inventory.manager.status_oversized");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (path != null && !Files.isRegularFile(path.resolve("settings.gradle")))
            path = path.getParent();
        assertNotNull(path, "Repository root not found");
        return path;
    }

    @Test void managerTranslationsExistInAllSupportedLocales() throws Exception {
        Path root = root();
        for (String locale : Set.of("en_us", "zh_cn", "zh_tw")) {
            Path file = root.resolve("src/main/resources/assets/dds-tweak/lang/" + locale + ".json");
            JsonObject translations = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (String key : REQUIRED)
                assertTrue(translations.has(key), locale + " is missing " + key);
        }
    }

    @Test void mainMenuUsesOneDtManagerAndRemovesTheTwoPageEditor() throws Exception {
        Path root = root();
        String entry = Files.readString(root.resolve(
                "src/main/java/ddstweak/mixin/integration/schematicinventory/InventoryMainMenuMixin.java"));
        String screen = Files.readString(root.resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryBindingManagerScreen.java"));

        assertTrue(entry.contains("new SchematicInventoryBindingManagerScreen"));
        assertFalse(entry.contains("SchematicInventoryBindingMenu"));
        assertFalse(entry.contains("SchematicInventoryBindingScreen"));
        assertTrue(screen.contains("extends CarpetRuleScaledScreen"));
        assertTrue(screen.contains("DdsManagerUiStyle"));
        assertTrue(screen.contains("DdsListScroll"));
        assertTrue(screen.contains("SharedScreenBackground"));
        assertTrue(screen.contains("SchematicInventoryBindingClient.editAll"));
        assertTrue(screen.contains("extractRenderState(GuiGraphicsExtractor"));
        assertTrue(screen.contains("withinLimits()"));
        assertFalse(Files.exists(root.resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryBindingMenu.java")));
        assertFalse(Files.exists(root.resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryBindingScreen.java")));
    }


    @Test void managerSectionsUseAlignedCompactLayout() throws Exception {
        Path root = root();
        String screen = Files.readString(root.resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryBindingManagerScreen.java"));
        String layout = Files.readString(root.resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryBindingManagerLayout.java"));

        assertFalse(screen.contains("manager(\"binding_settings\")"));
        assertTrue(layout.contains("headerRuleY = 46"));
        assertTrue(layout.contains("panelHeaderRuleY = 86"));
        assertTrue(layout.contains("placementListY = 96"));
        assertTrue(layout.contains("placementListHeight = 364"));
        assertTrue(layout.contains("modeY = placementListY"));
        assertTrue(layout.contains("descriptionY = 70"));
        assertTrue(layout.contains("descriptionDetailWidth = 250"));
        assertTrue(layout.contains("areaListX = 336, areaListY = 160, areaListWidth = 596"));
        assertTrue(layout.contains("areaListRuleY = 154"));
        assertTrue(layout.contains("applyX = 740, applyWidth = 100, cancelX = 846, cancelWidth = 100, footerButtonHeight = 20"));
        assertTrue(layout.contains("footerTextX = 14"));
        assertTrue(screen.contains("SharedScreenBackground.rule(graphics, 14, layout.headerRuleY, 932)"));
        assertTrue(screen.contains("layout.descriptionX + layout.descriptionWidth - detailWidth"));
        assertFalse(screen.contains("layout.descriptionY + 16"));
        assertFalse(screen.contains("fit(placement.getName(), right - x)"));
        assertTrue(screen.contains("DdsManagerUiStyle.rounded(graphics, x, y, x + w, y + h, 6"));
        assertTrue(screen.contains("addRenderableWidget(applyButton)"));
        assertTrue(screen.contains("addRenderableWidget(cancelButton)"));
        assertFalse(screen.contains("drawFooterButtons(graphics)"));
        assertFalse(screen.contains("DdsManagerUiStyle.toolbarButton(graphics"));
        assertFalse(screen.contains("DdsManagerUiStyle.tabBackground(graphics, x, y"));
        assertTrue(screen.contains("layout.footerTextX, layout.footerTextY"));

        String result = screen.substring(screen.indexOf("private void drawMatchResult"),
                screen.indexOf("private void drawAreas"));
        assertTrue(result.contains("SharedScreenBackground.rule"));
        assertTrue(result.contains("SchematicInventoryBindingManagerLayout.ROW_HEIGHT"));
        assertFalse(result.contains("y + 72"));

        String areas = screen.substring(screen.indexOf("private void drawAreas"),
                screen.indexOf("private List<AreaRow>"));
        assertTrue(areas.contains("SharedScreenBackground.rule"));
        assertTrue(areas.contains("rowY + 8"));
        assertTrue(areas.contains("rowY + 20"));
        assertTrue(areas.contains("selectedArea ? DdsUiPalette.SELECTED"));
        assertFalse(areas.contains("manager(\"selected\")"));
        assertFalse(areas.contains("manager(\"not_selected\")"));
        assertFalse(areas.contains("shownState"));
        assertFalse(areas.contains("ruleCardBackground"));
        assertFalse(areas.contains("selectedAccent"));
    }

    @Test void customHitTargetsUseTheMinecraft263LeftButtonConstant() throws Exception {
        String screen = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryBindingManagerScreen.java"));

        assertTrue(screen.contains("InputConstants.MOUSE_BUTTON_LEFT"));
        assertFalse(screen.contains("if (button != 0)"));
    }

    @Test void footerActionsAreNativeMinecraftButtons() throws Exception {
        String screen = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryBindingManagerScreen.java"));

        assertTrue(screen.contains("Button.builder"));
        assertTrue(screen.contains("addRenderableWidget(applyButton)"));
        assertTrue(screen.contains("addRenderableWidget(cancelButton)"));
        assertFalse(screen.contains("drawFooterButton"));
        assertTrue(screen.contains("applyButton.active = canApply()"));
        assertFalse(screen.contains("DdsManagerUiStyle.toolbarButton(graphics"));
    }

    @Test void bindingManagerReusesDtCheckboxAndKeepsAreaSelectionSubtle() throws Exception {
        Path root = root();
        String screen = Files.readString(root.resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryBindingManagerScreen.java"));
        String sharedStyle = Files.readString(root.resolve(
                "src/main/java/ddstweak/gui/DdsManagerUiStyle.java"));
        String carpetStyle = Files.readString(root.resolve(
                "src/main/java/ddstweak/feature/carpetrules/CarpetRuleUiStyle.java"));

        assertTrue(screen.contains("DdsManagerUiStyle.drawCheckbox("));
        assertFalse(screen.contains("drawSelectionMark("));
        assertTrue(screen.contains("SharedScreenBackground.rule(graphics, layout.leftX + 12, layout.panelHeaderRuleY"));
        assertTrue(screen.contains("SharedScreenBackground.rule(graphics, layout.rightX + 14, layout.panelHeaderRuleY"));
        assertFalse(screen.contains("layout.descriptionX + layout.descriptionWidth, layout.descriptionY"));
        assertTrue(sharedStyle.contains("public static void drawCheckbox("));
        assertTrue(carpetStyle.contains("DdsManagerUiStyle.drawCheckbox(g,x,y,checked)"));
    }

}
