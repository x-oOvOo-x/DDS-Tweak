package ddstweak.integration.dds.schematicinventory;

//#if MC >= 12111
//#if MC >= 260300
//$$ import com.mojang.blaze3d.platform.InputConstants;
//#else

//#endif
import ddstweak.feature.carpetrules.CarpetRuleNativeTooltip;
import ddstweak.feature.carpetrules.CarpetRuleScaledScreen;
import ddstweak.feature.materialsupply.MaterialArea;
import ddstweak.feature.materialsupply.MaterialSourceCatalog;
import ddstweak.feature.materialsupply.MaterialSupplyClientAreas;
import ddstweak.gui.DdsListScroll;
import ddstweak.gui.DdsManagerUiStyle;
import ddstweak.gui.DdsUiPalette;
import ddstweak.gui.SharedScreenBackground;
import ddstweak.platform.minecraft.MinecraftCompat;
import ddstweak.platform.minecraft.ScreenRenderCompat;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
//#if MC >= 260100
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//#else
import net.minecraft.client.gui.GuiGraphics;
//#endif
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import static ddstweak.integration.dds.schematicinventory.SchematicInventoryBinding.Mode.AUTO;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryBinding.Mode.MANUAL;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryBinding.Mode.NONE;

/**
 * Single-screen DT manager for loaded placements and their inventory sources.
 * 在同一 DT 管理界面中查看投影，并编辑各投影的库存来源。
 */
public final class SchematicInventoryBindingManagerScreen extends CarpetRuleScaledScreen {
    private enum ScrollTarget { NONE, PLACEMENTS, AREAS }
    private record AreaRow(String id, MaterialArea area) {}

    private static final class Draft {
        private SchematicInventoryBinding original;
        private SchematicInventoryBinding.Mode mode;
        private final LinkedHashSet<String> areaIds;

        Draft(SchematicInventoryBinding binding) {
            original = binding;
            mode = binding.mode;
            areaIds = new LinkedHashSet<>(binding.areaIds);
        }

        boolean dirty() {
            return mode != original.mode
                    || mode == MANUAL && !areaIds.equals(new LinkedHashSet<>(original.areaIds));
        }

        boolean valid() { return mode != MANUAL || !areaIds.isEmpty(); }

        SchematicInventoryBinding value() {
            return new SchematicInventoryBinding(mode,
                    mode == MANUAL ? new ArrayList<>(areaIds) : Collections.emptyList());
        }

        void commit() { original = value(); }
    }

    private final Screen parent;
    private Button applyButton, cancelButton;
    private final DdsListScroll placementScroll = new DdsListScroll(
            SchematicInventoryBindingManagerLayout.ROW_HEIGHT, SchematicInventoryBindingManagerLayout.ROW_GAP);
    private final DdsListScroll areaScroll = new DdsListScroll(
            SchematicInventoryBindingManagerLayout.ROW_HEIGHT, SchematicInventoryBindingManagerLayout.ROW_GAP);
    private final Map<UUID, Draft> drafts = new LinkedHashMap<>();
    private List<SchematicPlacement> placements = Collections.emptyList();
    private MaterialSourceCatalog catalog;
    private SchematicInventoryBindingManagerLayout layout;
    private UUID selectedPlacement;
    private boolean loaded, sessionAvailable, persistent;
    private ScrollTarget dragging = ScrollTarget.NONE;
    private String feedback = "", hoverHint = "";
    private int feedbackColor = 0xFFFFD183, mouseX, mouseY;

    public SchematicInventoryBindingManagerScreen(Screen parent) {
        super(Component.translatable("dds-tweak.schematic_inventory.manager.title"));
        this.parent = parent;
    }

    @Override protected void init() {
        initRuleCanvas();
        layout = SchematicInventoryBindingManagerLayout.of(width, height);
        if (!loaded) loadState();
        applyButton = button(layout.applyX, layout.footerY, layout.applyWidth, layout.footerButtonHeight,
                manager("apply_all"), this::apply);
        cancelButton = button(layout.cancelX, layout.footerY, layout.cancelWidth, layout.footerButtonHeight,
                label("cancel"), this::onClose);
        applyButton.active = canApply();
        addRenderableWidget(applyButton);
        addRenderableWidget(cancelButton);
    }

    private Button button(int x, int y, int width, int height, String text, Runnable action) {
        return Button.builder(Component.literal(text), button -> action.run())
                .bounds(x, y, width, height).build();
    }

    private void loadState() {
        Minecraft mc = Minecraft.getInstance();
        catalog = MaterialSupplyClientAreas.snapshot();
        SchematicInventoryBindingClient.reconcile(mc, catalog);
        placements = new ArrayList<>(DataManager.getSchematicPlacementManager().getAllSchematicsPlacements());
        drafts.clear();
        sessionAvailable = mc.player != null && mc.level != null && mc.getConnection() != null;
        if (sessionAvailable) {
            for (SchematicPlacement placement : placements) {
                SchematicInventoryBinding binding = SchematicInventoryBindingClient.get(mc, placement.getHashId());
                if (binding == null) {
                    sessionAvailable = false;
                    break;
                }
                drafts.put(placement.getHashId(), new Draft(binding));
            }
        }
        if (!sessionAvailable) drafts.clear();
        persistent = sessionAvailable && SchematicInventoryBindingClient.isPersistent(mc);
        selectedPlacement = placements.isEmpty() ? null : placements.get(0).getHashId();
        loaded = true;
    }

    private SchematicPlacement currentPlacement() {
        if (selectedPlacement == null) return null;
        for (SchematicPlacement placement : placements)
            if (selectedPlacement.equals(placement.getHashId())) return placement;
        return null;
    }

    private Draft currentDraft() {
        return selectedPlacement == null ? null : drafts.get(selectedPlacement);
    }

    private int dirtyCount() {
        int count = 0;
        for (Draft draft : drafts.values()) if (draft.dirty()) count++;
        return count;
    }

    private boolean canApply() {
        if (!sessionAvailable || dirtyCount() == 0) return false;
        for (Draft draft : drafts.values()) if (draft.dirty() && !draft.valid()) return false;
        return true;
    }

    private String modeLabel(SchematicInventoryBinding.Mode mode) {
        return label(switch (mode) {
            case AUTO -> "auto";
            case MANUAL -> "manual";
            case NONE -> "none";
        });
    }

    private String bindingStatus(SchematicPlacement placement, Draft draft) {
        if (!sessionAvailable || draft == null) return label("unavailable");
        if (draft.mode == NONE) return manager("status_none");
        if (catalog == null) return manager("catalog_unavailable");
        if (draft.mode == MANUAL && draft.areaIds.isEmpty()) return manager("empty_manual");
        SchematicInventoryBinding.Resolution resolution = draft.value().resolve(placement.getName(), catalog.areas());
        if (resolution.status == SchematicInventoryBinding.Status.READY && hasOversizedArea(resolution))
            return manager("status_oversized");
        return switch (resolution.status) {
            case READY -> {
                String result = manager("status_ready", resolution.areas.size());
                if (draft.mode == AUTO && !resolution.areas.isEmpty())
                    result += " · " + resolution.areas.get(0).name;
                yield result;
            }
            case UNBOUND -> manager("status_unbound");
            case AMBIGUOUS -> manager("status_ambiguous");
            case DISABLED -> manager("status_disabled");
            case INVALID -> manager("status_invalid");
        };
    }

    private int bindingStatusColor(SchematicPlacement placement, Draft draft) {
        if (draft == null || draft.mode == NONE) return 0xFFBFC3CC;
        if (catalog == null || draft.mode == MANUAL && draft.areaIds.isEmpty()) return 0xFFFFD183;
        SchematicInventoryBinding.Resolution resolution = draft.value().resolve(placement.getName(), catalog.areas());
        if (resolution.status == SchematicInventoryBinding.Status.READY && hasOversizedArea(resolution))
            return 0xFFFFD183;
        return switch (resolution.status) {
            case READY -> 0xFFADDDBF;
            case UNBOUND, AMBIGUOUS, DISABLED, INVALID -> 0xFFFFD183;
        };
    }

    private boolean hasOversizedArea(SchematicInventoryBinding.Resolution resolution) {
        for (MaterialArea area : resolution.areas) if (!area.withinLimits()) return true;
        return false;
    }

//#if MC >= 260100
    //$$ private void drawPanels(GuiGraphicsExtractor graphics) {
//#else
    private void drawPanels(GuiGraphics graphics) {
//#endif
        DdsManagerUiStyle.rounded(graphics, layout.leftX, layout.panelY,
                layout.leftX + layout.leftWidth, layout.panelY + layout.panelHeight, 9, DdsUiPalette.PANEL);
        DdsManagerUiStyle.rounded(graphics, layout.rightX, layout.panelY,
                layout.rightX + layout.rightWidth, layout.panelY + layout.panelHeight, 9, DdsUiPalette.PANEL);
        SharedScreenBackground.rule(graphics, 14, layout.headerRuleY, 932);
        SharedScreenBackground.rule(graphics, layout.leftX + 12, layout.panelHeaderRuleY, layout.leftWidth - 24);
        SharedScreenBackground.rule(graphics, layout.rightX + 14, layout.panelHeaderRuleY, layout.rightWidth - 28);
        SharedScreenBackground.rule(graphics, 14, layout.footerRuleY, 932);
    }

//#if MC >= 260100
    //$$ private void draw(GuiGraphicsExtractor graphics, int mx, int my) {
//#else
    private void draw(GuiGraphics graphics, int mx, int my) {
//#endif
        mouseX = mx;
        mouseY = my;
        hoverHint = "";
        drawHeader(graphics);
        drawPlacements(graphics);
        drawBinding(graphics);
        drawFooter(graphics);
    }

//#if MC >= 260100
    //$$ private void drawHeader(GuiGraphicsExtractor graphics) {
//#else
    private void drawHeader(GuiGraphics graphics) {
//#endif
        ScreenRenderCompat.text(graphics, font, manager("title"), 14, 14, 0xFFFFFFFF, true);
        ScreenRenderCompat.text(graphics, font, fit(manager("subtitle"), 932), 14, 34, 0xFFBFC3CC, false);
    }

//#if MC >= 260100
    //$$ private void drawPlacements(GuiGraphicsExtractor graphics) {
//#else
    private void drawPlacements(GuiGraphics graphics) {
//#endif
        int x = layout.placementListX, y = layout.placementListY, w = layout.placementListWidth;
        ScreenRenderCompat.text(graphics, font, fit(manager("placements") + " (" + placements.size() + ")", w),
                layout.leftX + 12, layout.panelY + 12, 0xFFE8F0F2, true);
        if (placements.isEmpty()) {
            ScreenRenderCompat.text(graphics, font, fit(manager("empty_placements"), w),
                    x + 2, y + 12, 0xFFBFC3CC, false);
            return;
        }
        placementScroll.animate(placements.size(), layout.placementListHeight);
        int first = Math.max(0, (int) (placementScroll.position() / SchematicInventoryBindingManagerLayout.ROW_STRIDE));
        int last = Math.min(placements.size(), first + layout.placementListHeight / SchematicInventoryBindingManagerLayout.ROW_STRIDE + 3);
        ScreenRenderCompat.beginScissor(graphics, x - 2, y, x + w + 2, y + layout.placementListHeight);
        for (int i = first; i < last; i++) {
            int rowY = placementScroll.top(y, i);
            if (rowY + SchematicInventoryBindingManagerLayout.ROW_HEIGHT <= y
                    || rowY >= y + layout.placementListHeight) continue;
            SchematicPlacement placement = placements.get(i);
            Draft draft = drafts.get(placement.getHashId());
            boolean selected = placement.getHashId().equals(selectedPlacement);
            boolean hovered = hit(mouseX, mouseY, x, rowY, w, SchematicInventoryBindingManagerLayout.ROW_HEIGHT);
            DdsManagerUiStyle.ruleCardBackground(graphics, x, rowY, x + w,
                    SchematicInventoryBindingManagerLayout.ROW_HEIGHT, selected, hovered);
            ScreenRenderCompat.text(graphics, font, fit(placement.getName(), w - 20),
                    x + 10, rowY + 8, 0xFFFFFFFF, true);
            String status = draft == null ? label("unavailable") : bindingStatus(placement, draft);
            String detail = draft == null ? status : modeLabel(draft.mode) + " · " + status
                    + (draft.dirty() ? " · " + manager("pending_mark") : "");
            int detailColor = draft == null || draft.dirty() ? 0xFFFFD183 : bindingStatusColor(placement, draft);
            ScreenRenderCompat.scaledText(graphics, font, fit(detail, (int) ((w - 20) / 0.85F)),
                    x + 10, rowY + 20, detailColor, 0.85F);
        }
        ScreenRenderCompat.endScissor(graphics);
        drawScrollbar(graphics, placementScroll, x + w + 2, y, placements.size(), layout.placementListHeight);
    }

//#if MC >= 260100
    //$$ private void drawBinding(GuiGraphicsExtractor graphics) {
//#else
    private void drawBinding(GuiGraphics graphics) {
//#endif
        SchematicPlacement placement = currentPlacement();
        Draft draft = currentDraft();
        int x = layout.descriptionX;
        if (placement == null || draft == null) {
            ScreenRenderCompat.text(graphics, font,
                    placements.isEmpty() ? manager("empty_placements") : manager("session_unavailable"),
                    x, layout.descriptionY, 0xFFBFC3CC, false);
            return;
        }
        drawDescription(graphics, placement, draft);
        drawModeButtons(graphics, draft);
        if (draft.mode == MANUAL) drawAreas(graphics, draft);
        else drawMatchResult(graphics, placement, draft);
    }

//#if MC >= 260100
    //$$ private void drawModeButtons(GuiGraphicsExtractor graphics, Draft draft) {
//#else
    private void drawModeButtons(GuiGraphics graphics, Draft draft) {
//#endif
        SchematicInventoryBinding.Mode[] modes = { AUTO, MANUAL, NONE };
        for (int i = 0; i < modes.length; i++) {
            SchematicInventoryBinding.Mode mode = modes[i];
            int x = layout.modeButtonX(i), y = layout.modeY, w = layout.modeButtonWidth, h = layout.modeButtonHeight;
            boolean selected = draft.mode == mode;
            boolean enabled = sessionAvailable && (mode != MANUAL || catalog != null);
            boolean hovered = enabled && hit(mouseX, mouseY, x, y, w, h);
            DdsManagerUiStyle.rounded(graphics, x, y, x + w, y + h, 6,
                    selected ? DdsUiPalette.SELECTED
                            : hovered && enabled ? DdsUiPalette.HOVER
                            : enabled ? DdsUiPalette.ROW : 0xFF30363C);
            String text = fit(modeLabel(mode), w - 16);
            ScreenRenderCompat.text(graphics, font, text, x + (w - font.width(text)) / 2,
                    DdsManagerUiStyle.visualTextY(y, h, font.lineHeight),
                    enabled ? 0xFFE8F0F2 : 0xFF8B969B, true);
            if (!enabled && hit(mouseX, mouseY, x, y, w, h))
                hoverHint = sessionAvailable ? manager("catalog_unavailable") : manager("session_unavailable");
        }
    }

//#if MC >= 260100
    //$$ private void drawDescription(GuiGraphicsExtractor graphics, SchematicPlacement placement, Draft draft) {
//#else
    private void drawDescription(GuiGraphics graphics, SchematicPlacement placement, Draft draft) {
//#endif
        String hint = switch (draft.mode) {
            case AUTO -> manager("auto_hint");
            case MANUAL -> manager("manual_hint");
            case NONE -> manager("none_hint");
        };
        String detail = draft.mode == MANUAL
                ? catalog == null ? manager("manual_detail") : bindingStatus(placement, draft)
                : draft.mode == AUTO ? manager("auto_detail") : manager("none_detail");
        float scale = 0.85F;
        String shownDetail = fit(detail, (int) (layout.descriptionDetailWidth / scale));
        int detailWidth = Math.round(font.width(shownDetail) * scale);
        int hintWidth = Math.max(0, layout.descriptionWidth - detailWidth - layout.descriptionGap);
        String shownHint = fit(hint, (int) (hintWidth / scale));
        ScreenRenderCompat.scaledText(graphics, font, shownHint,
                layout.descriptionX, layout.descriptionY, 0xFFE8F0F2, scale);
        ScreenRenderCompat.scaledText(graphics, font, shownDetail,
                layout.descriptionX + layout.descriptionWidth - detailWidth, layout.descriptionY,
                draft.mode == MANUAL && catalog != null ? bindingStatusColor(placement, draft) : 0xFFBFC3CC, scale);
    }

//#if MC >= 260100
    //$$ private void drawMatchResult(GuiGraphicsExtractor graphics, SchematicPlacement placement, Draft draft) {
//#else
    private void drawMatchResult(GuiGraphics graphics, SchematicPlacement placement, Draft draft) {
//#endif
        int x = layout.areaListX, y = layout.matchResultY, w = layout.areaListWidth;
        ScreenRenderCompat.text(graphics, font, manager("match_result"),
                x, layout.areaTitleY, 0xFFE8F0F2, true);
        SharedScreenBackground.rule(graphics, x, layout.areaListRuleY, w);
        DdsManagerUiStyle.rounded(graphics, x, y, x + w,
                y + SchematicInventoryBindingManagerLayout.ROW_HEIGHT, 7, DdsUiPalette.ROW);
        ScreenRenderCompat.text(graphics, font, fit(bindingStatus(placement, draft), w - 24),
                x + 12, DdsManagerUiStyle.visualTextY(y,
                        SchematicInventoryBindingManagerLayout.ROW_HEIGHT, font.lineHeight),
                bindingStatusColor(placement, draft), false);
    }

//#if MC >= 260100
    //$$ private void drawAreas(GuiGraphicsExtractor graphics, Draft draft) {
//#else
    private void drawAreas(GuiGraphics graphics, Draft draft) {
//#endif
        List<AreaRow> rows = areaRows(draft);
        String title = fit(manager("areas") + " (" + rows.size() + ")", layout.areaListWidth - 150);
        String selected = label("selected_areas", draft.areaIds.size(), 32);
        ScreenRenderCompat.text(graphics, font, title, layout.areaListX, layout.areaTitleY, 0xFFE8F0F2, true);
        ScreenRenderCompat.text(graphics, font, fit(selected, 220),
                layout.areaListX + layout.areaListWidth - font.width(fit(selected, 220)),
                layout.areaTitleY, 0xFFBFC3CC, false);
        SharedScreenBackground.rule(graphics, layout.areaListX, layout.areaListRuleY, layout.areaListWidth);
        if (catalog == null) {
            ScreenRenderCompat.text(graphics, font, manager("catalog_unavailable"),
                    layout.areaListX, layout.areaListY + 12, 0xFFFFD183, false);
            return;
        }
        if (rows.isEmpty()) {
            ScreenRenderCompat.text(graphics, font, manager("empty_areas"),
                    layout.areaListX, layout.areaListY + 12, 0xFFBFC3CC, false);
            return;
        }
        areaScroll.animate(rows.size(), layout.areaListHeight);
        int first = Math.max(0, (int) (areaScroll.position() / SchematicInventoryBindingManagerLayout.ROW_STRIDE));
        int last = Math.min(rows.size(), first + layout.areaListHeight / SchematicInventoryBindingManagerLayout.ROW_STRIDE + 3);
        ScreenRenderCompat.beginScissor(graphics, layout.areaListX - 2, layout.areaListY,
                layout.areaListX + layout.areaListWidth + 2, layout.areaListY + layout.areaListHeight);
        for (int i = first; i < last; i++) {
            int rowY = areaScroll.top(layout.areaListY, i);
            if (rowY + SchematicInventoryBindingManagerLayout.ROW_HEIGHT <= layout.areaListY
                    || rowY >= layout.areaListY + layout.areaListHeight) continue;
            AreaRow row = rows.get(i);
            boolean selectedArea = draft.areaIds.contains(row.id());
            boolean missing = row.area() == null;
            boolean oversized = !missing && !row.area().withinLimits();
            boolean disabled = !missing && !row.area().enabled;
            boolean selectable = selectedArea || !missing && !disabled && !oversized && draft.areaIds.size() < 32;
            boolean hovered = hit(mouseX, mouseY, layout.areaListX, rowY,
                    layout.areaListWidth, SchematicInventoryBindingManagerLayout.ROW_HEIGHT);
            DdsManagerUiStyle.rounded(graphics, layout.areaListX, rowY,
                    layout.areaListX + layout.areaListWidth, rowY + SchematicInventoryBindingManagerLayout.ROW_HEIGHT,
                    7, selectedArea ? DdsUiPalette.SELECTED
                            : hovered && selectable ? DdsUiPalette.HOVER : DdsUiPalette.ROW);
            ScreenRenderCompat.translated(graphics, 0.0F, 0.5F,
                    () -> DdsManagerUiStyle.drawCheckbox(graphics, layout.areaListX + 9, rowY + 12, selectedArea));
            String name = missing ? label("missing") + " (" + row.id().substring(0, 8) + ")" : row.area().name;
            String detail = missing ? row.id() : row.area().dimension + " | "
                    + (row.area().maxX - row.area().minX + 1) + " × "
                    + (row.area().maxY - row.area().minY + 1) + " × "
                    + (row.area().maxZ - row.area().minZ + 1);

            ScreenRenderCompat.text(graphics, font, fit(name, layout.areaListWidth - 150),
                    layout.areaListX + 28, rowY + 8, missing ? 0xFFFFD183 : 0xFFFFFFFF, true);
            ScreenRenderCompat.scaledText(graphics, font, fit(detail, (int) ((layout.areaListWidth - 147) / 0.85F)),
                    layout.areaListX + 28, rowY + 20, 0xFFBFC3CC, 0.85F);

            if (hovered && !selectable) hoverHint = missing ? label("missing")
                    : oversized ? manager("status_oversized") : disabled ? label("disabled") : manager("limit_reached");
        }
        ScreenRenderCompat.endScissor(graphics);
        drawScrollbar(graphics, areaScroll, layout.areaListX + layout.areaListWidth + 2,
                layout.areaListY, rows.size(), layout.areaListHeight);
    }

    private List<AreaRow> areaRows(Draft draft) {
        Map<String, MaterialArea> rows = new LinkedHashMap<>();
        if (catalog != null) for (MaterialArea area : catalog.areas()) rows.put(area.id, area);
        for (String id : draft.areaIds) rows.putIfAbsent(id, null);
        List<AreaRow> result = new ArrayList<>(rows.size());
        for (Map.Entry<String, MaterialArea> entry : rows.entrySet())
            result.add(new AreaRow(entry.getKey(), entry.getValue()));
        return result;
    }

//#if MC >= 260100
    //$$ private void drawScrollbar(GuiGraphicsExtractor graphics, DdsListScroll scroll, int x, int y, int count, int height) {
//#else
    private void drawScrollbar(GuiGraphics graphics, DdsListScroll scroll, int x, int y, int count, int height) {
//#endif
        if (scroll.max(count, height) <= 0) return;
        DdsManagerUiStyle.rounded(graphics, x, y, x + 4, y + height, 2, 0x553B4449);
        int thumbHeight = scroll.thumbHeight(count, height, height);
        int thumbY = scroll.thumbTop(y, count, height, height);
        DdsManagerUiStyle.rounded(graphics, x, thumbY, x + 4, thumbY + thumbHeight, 2, 0xFF859A90);
    }

//#if MC >= 260100
    //$$ private void drawFooter(GuiGraphicsExtractor graphics) {
//#else
    private void drawFooter(GuiGraphics graphics) {
//#endif
        String status;
        if (!feedback.isEmpty()) status = feedback;
        else if (!sessionAvailable && !placements.isEmpty()) status = manager("session_unavailable");
        else status = dirtyCount() == 0 ? manager("no_pending") : manager("pending", dirtyCount());
        if (sessionAvailable && !persistent && !placements.isEmpty())
            status += " · " + manager("session_only");
        int statusColor = !feedback.isEmpty() ? feedbackColor
                : !sessionAvailable && !placements.isEmpty() ? 0xFFFFD183 : 0xFFBFC3CC;
        ScreenRenderCompat.text(graphics, font, fit(status, layout.footerTextWidth),
                layout.footerTextX, layout.footerTextY, statusColor, false);
    }


//#if MC >= 260100
    //$$ private void drawHoverHint(GuiGraphicsExtractor graphics) {
//#else
    private void drawHoverHint(GuiGraphics graphics) {
//#endif
        if (!hoverHint.isEmpty()) CarpetRuleNativeTooltip.draw(graphics, font,
                Collections.singletonList(Component.literal(hoverHint)), mouseX, mouseY, width, height);
    }

    private void apply() {
        if (!sessionAvailable) {
            feedback = manager("session_unavailable");
            feedbackColor = 0xFFFFD183;
            return;
        }
        Map<UUID, SchematicInventoryBinding> updates = new LinkedHashMap<>();
        for (Map.Entry<UUID, Draft> entry : drafts.entrySet()) {
            Draft draft = entry.getValue();
            if (!draft.dirty()) continue;
            if (!draft.valid()) {
                feedback = manager("empty_manual");
                feedbackColor = 0xFFFFD183;
                return;
            }
            updates.put(entry.getKey(), draft.value());
        }
        if (updates.isEmpty()) return;

        List<SchematicPlacement> currentPlacements = new ArrayList<>(
                DataManager.getSchematicPlacementManager().getAllSchematicsPlacements());
        Set<UUID> loadedIds = new HashSet<>();
        Set<UUID> snapshotIds = new HashSet<>();
        for (SchematicPlacement placement : currentPlacements) loadedIds.add(placement.getHashId());
        for (SchematicPlacement placement : placements) snapshotIds.add(placement.getHashId());
        if (!loadedIds.equals(snapshotIds) || !loadedIds.containsAll(updates.keySet())) {
            feedback = manager("placement_changed");
            feedbackColor = 0xFFFFD183;
            return;
        }
        if (!SchematicInventoryBindingClient.editAll(Minecraft.getInstance(), updates)) {
            feedback = label("save_failed");
            feedbackColor = 0xFFFFD183;
            return;
        }
        for (UUID id : updates.keySet()) drafts.get(id).commit();
        placements = currentPlacements;
        feedback = manager("saved");
        feedbackColor = 0xFFADDDBF;
    }

    private void toggleArea(Draft draft, AreaRow row) {
        if (draft.areaIds.remove(row.id())) {
            feedback = "";
            return;
        }
        if (row.area() == null) feedback = label("missing");
        else if (!row.area().withinLimits()) feedback = manager("status_oversized");
        else if (!row.area().enabled) feedback = label("disabled");
        else if (draft.areaIds.size() >= 32) feedback = manager("limit_reached");
        else {
            draft.areaIds.add(row.id());
            feedback = "";
            return;
        }
        feedbackColor = 0xFFFFD183;
    }

    private void changeMode(Draft draft, SchematicInventoryBinding.Mode mode) {
        if (!sessionAvailable) feedback = manager("session_unavailable");
        else if (mode == MANUAL && catalog == null) feedback = manager("catalog_unavailable");
        else {
            draft.mode = mode;
            areaScroll.reset();
            feedback = "";
        }
        feedbackColor = 0xFFFFD183;
    }

    private boolean click(double x, double y, int button) {
//#if MC >= 260300
        //$$ int leftButton = InputConstants.MOUSE_BUTTON_LEFT;
//#else
        int leftButton = 0;
//#endif
        if (button != leftButton) return false;
        if (startScrollbar(ScrollTarget.PLACEMENTS, x, y)) return true;
        if (hit(x, y, layout.placementListX, layout.placementListY,
                layout.placementListWidth, layout.placementListHeight)) {
            int index = placementScroll.hit(y, layout.placementListY, placements.size(), layout.placementListHeight);
            if (index >= 0) {
                selectedPlacement = placements.get(index).getHashId();
                areaScroll.reset();
                feedback = "";
                return true;
            }
            return true;
        }

        Draft draft = currentDraft();
        if (draft != null) {
            for (int i = 0; i < 3; i++) {
                int modeX = layout.modeButtonX(i);
                if (hit(x, y, modeX, layout.modeY, layout.modeButtonWidth, layout.modeButtonHeight)) {
                    changeMode(draft, new SchematicInventoryBinding.Mode[]{AUTO, MANUAL, NONE}[i]);
                    return true;
                }
            }
            if (draft.mode == MANUAL && catalog != null) {
                if (startScrollbar(ScrollTarget.AREAS, x, y)) return true;
                if (hit(x, y, layout.areaListX, layout.areaListY,
                        layout.areaListWidth, layout.areaListHeight)) {
                    List<AreaRow> rows = areaRows(draft);
                    int index = areaScroll.hit(y, layout.areaListY, rows.size(), layout.areaListHeight);
                    if (index >= 0) {
                        toggleArea(draft, rows.get(index));
                        return true;
                    }
                    return true;
                }
            }
        }
        return hit(x, y, layout.leftX, layout.panelY, layout.leftWidth, layout.panelHeight)
                || hit(x, y, layout.rightX, layout.panelY, layout.rightWidth, layout.panelHeight);
    }

    private boolean startScrollbar(ScrollTarget target, double x, double y) {
        int trackX, top, height, count;
        DdsListScroll scroll;
        if (target == ScrollTarget.PLACEMENTS) {
            trackX = layout.placementListX + layout.placementListWidth + 2;
            top = layout.placementListY; height = layout.placementListHeight;
            count = placements.size(); scroll = placementScroll;
        } else if (target == ScrollTarget.AREAS) {
            Draft draft = currentDraft();
            if (draft == null || catalog == null) return false;
            trackX = layout.areaListX + layout.areaListWidth + 2;
            top = layout.areaListY; height = layout.areaListHeight;
            count = areaRows(draft).size(); scroll = areaScroll;
        } else return false;
        if (scroll.max(count, height) <= 0 || !hit(x, y, trackX - 4, top, 12, height)) return false;
        dragging = target;
        setScrollFromTrack(scroll, y, top, height, count);
        return true;
    }

    private void setScrollFromTrack(DdsListScroll scroll, double y, int top, int height, int count) {
        int thumb = scroll.thumbHeight(count, height, height);
        int travel = Math.max(1, height - thumb);
        scroll.scrollToFraction((y - top - thumb / 2.0) / travel, count, height);
    }

    private void dragScrollbar(double y) {
        if (dragging == ScrollTarget.PLACEMENTS)
            setScrollFromTrack(placementScroll, y, layout.placementListY,
                    layout.placementListHeight, placements.size());
        else if (dragging == ScrollTarget.AREAS) {
            Draft draft = currentDraft();
            if (draft != null) setScrollFromTrack(areaScroll, y, layout.areaListY,
                    layout.areaListHeight, areaRows(draft).size());
        }
    }

    private boolean scrollList(double x, double y, double amount) {
        if (amount == 0) return false;
        if (hit(x, y, layout.placementListX, layout.placementListY,
                layout.placementListWidth, layout.placementListHeight)) {
            placementScroll.wheel(amount, placements.size(), layout.placementListHeight);
            return true;
        }
        Draft draft = currentDraft();
        if (draft != null && draft.mode == MANUAL && catalog != null
                && hit(x, y, layout.areaListX, layout.areaListY,
                layout.areaListWidth, layout.areaListHeight)) {
            areaScroll.wheel(amount, areaRows(draft).size(), layout.areaListHeight);
            return true;
        }
        return false;
    }

    private static boolean hit(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private String fit(String value, int maxWidth) {
        if (value == null || maxWidth <= 0) return "";
        if (font.width(value) <= maxWidth) return value;
        int end = value.length();
        while (end > 0 && font.width(value.substring(0, end) + "…") > maxWidth) end--;
        return value.substring(0, end) + "…";
    }

    private static String label(String key, Object... args) {
        return SchematicInventoryMaterialListClient.tr(key, args);
    }

    private static String manager(String key, Object... args) {
        return label("manager." + key, args);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        MouseButtonEvent mapped = virtualMouse(event);
        if (super.mouseClicked(mapped, doubleClick)) return true;
        return click(mapped.x(), mapped.y(), mapped.button());
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        x = virtualMouseX(x);
        y = virtualMouseY(y);
        return scrollList(x, y, vertical) || super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging != ScrollTarget.NONE) {
            dragScrollbar(virtualMouseY(event.y()));
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != ScrollTarget.NONE) {
            dragging = ScrollTarget.NONE;
            return true;
        }
        return super.mouseReleased(event);
    }

    //#if MC >= 260400
    //$$ @Override public void extractRenderState(GuiGraphicsExtractor graphics) {
        //$$ int mouseX = graphics.mouseX(), mouseY = graphics.mouseY();
        //$$ renderRuleCanvas(graphics, () -> {
            //$$ drawPanels(graphics);
            //$$ draw(graphics, virtualMouseX(mouseX), virtualMouseY(mouseY));
            //$$ applyButton.active = canApply();
            //$$ ScreenRenderCompat.withExtractorMouse(graphics, virtualMouseX(mouseX), virtualMouseY(mouseY), () -> super.extractRenderState(graphics));
            //$$ drawHoverHint(graphics);
        //$$ });
    //$$ }
    //#elseif MC >= 260100
    //$$ @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        //$$ renderRuleCanvas(graphics, () -> {
            //$$ drawPanels(graphics);
            //$$ draw(graphics, virtualMouseX(mouseX), virtualMouseY(mouseY));
            //$$ applyButton.active = canApply();
            //$$ super.extractRenderState(graphics, virtualMouseX(mouseX), virtualMouseY(mouseY), partialTick);
            //$$ drawHoverHint(graphics);
        //$$ });
    //$$ }
    //#else
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderRuleCanvas(graphics, () -> {
            drawPanels(graphics);
            draw(graphics, virtualMouseX(mouseX), virtualMouseY(mouseY));
            applyButton.active = canApply();
            super.render(graphics, virtualMouseX(mouseX), virtualMouseY(mouseY), partialTick);
            drawHoverHint(graphics);
        });
    }
    //#endif

    @Override public void onClose() {
        MinecraftCompat.setScreen(minecraft, parent);
    }
}
//#else
//$$ public final class SchematicInventoryBindingManagerScreen {}
//#endif
