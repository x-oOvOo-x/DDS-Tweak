package ddstweak.integration.dds.schematicinventory;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SchematicInventoryMaterialHudContractTest {
    private static Path root() {
        for (Path path = Path.of("").toAbsolutePath(); path != null; path = path.getParent()) {
            if (Files.isRegularFile(path.resolve("settings.gradle"))) return path;
        }
        throw new IllegalStateException("Unable to locate repository root");
    }

    @Test void nativeHudUsesTheSameBoundInventoryDemandAsTheMaterialListScreen() throws Exception {
        String source = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryMaterialListClient.java"));
        assertTrue(source.contains("DataManager.getMaterialList()"));
        assertTrue(source.contains("getSelectedSchematicPlacement()"));
        assertTrue(source.contains("selected.getMaterialList()"));
        assertTrue(source.contains("getShouldRenderCustom()"));
        assertTrue(source.contains("private static MaterialListBase activeList"));
        assertTrue(source.contains("SchematicInventoryData.setMaterialDemand(mc,"));
        assertTrue(source.contains("MaterialListUtils.updateAvailableCounts(list.getMaterialsAll(), mc.player)"));
        String compact = source.replaceAll("\\s+", "");
        assertTrue(compact.contains("value.availableForNativeList(current)"));
        assertTrue(compact.contains("value.availableForHud(current,publishedStock.containsKey(entry))"));
        assertTrue(source.contains("activeList.getHudRenderer().shouldRenderInGuis()"));
        assertTrue(source.contains("SchematicInventoryData.pauseMaterialDemand()"));
        assertTrue(source.contains("previous.recreateFilteredList()"));
        assertTrue(source.contains("hudStatusSuffix()"));
        assertTrue(source.contains("case PARTIAL"));
        assertTrue(source.contains("case STALE, HISTORICAL"));
        String hudMixin = Files.readString(root().resolve(
                "src/main/java/ddstweak/mixin/integration/schematicinventory/MaterialListHudRendererMixin.java"));
        assertTrue(hudMixin.contains("getFormattedCountString"));
        assertTrue(hudMixin.contains("SchematicInventoryMaterialListClient.hudStatusSuffix()"));
        String mixins = Files.readString(root().resolve("src/main/resources/dds-tweak.mixins.json"));
        assertTrue(mixins.contains("integration.schematicinventory.MaterialListHudRendererMixin"));
        for (String locale : new String[]{"zh_cn", "en_us", "zh_tw"}) {
            String translations = Files.readString(root().resolve(
                    "src/main/resources/assets/dds-tweak/lang/" + locale + ".json"));
            assertTrue(translations.contains("dds-tweak.schematic_inventory.hud.partial"), locale);
            assertTrue(translations.contains("dds-tweak.schematic_inventory.hud.historical"), locale);
        }
    }

    @Test void hudFiltersItsOwnRowsAndInvalidatesOnAvailabilityChange() throws Exception {
        String client = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryMaterialListClient.java"));
        String hud = Files.readString(root().resolve(
                "src/main/java/ddstweak/mixin/integration/schematicinventory/MaterialListHudRendererMixin.java"));
        assertTrue(client.contains("hudFrame.select(nativeRows, maxLines"));
        assertTrue(client.contains("publishedWarehouse.get(id)"));
        assertTrue(client.contains("currentHudOwner(mc)"));
        assertTrue(client.contains("samePlacement(list)"));
        assertTrue(hud.contains("beginHudRender(materialList)"));
        assertTrue(hud.contains("mc.level == null || mc.player == null || mc.getConnection() == null"));
        assertTrue(hud.contains("cir.setReturnValue(0)"));
        assertTrue(hud.contains("cancellable = true, remap = false"));
        assertTrue(client.contains("value.availableForHud(confirmed, true)"));
        assertTrue(client.contains("entry.getCountAvailable() : value.availableForNativeList()"));
        assertTrue(client.contains("displayAvailable(value, entry.getCountAvailable(), original)"));
        assertTrue(client.contains("value.unconfirmedDisplayLabel(current)"));
        assertTrue(client.contains("hudRevision++"));
        assertTrue(hud.contains("@ModifyVariable(method = \"render\", at = @At(value = \"LOAD\", ordinal = 0)"));
        assertTrue(hud.contains("Ljava/util/List;sort(Ljava/util/Comparator;)V"));
        assertFalse(hud.contains("getMaterialsMissingOnly(Z)Ljava/util/List;"), "A wrapper can skip the producer invocation");
        assertTrue(hud.contains("MaterialListHudRenderer;getFormattedCountString(II)Ljava/lang/String;"));
        assertTrue(hud.contains("lastUpdateTime = 0;"));
        assertFalse(hud.contains("dds$hudRows"));
        assertTrue(hud.contains("hudMissingRows(materialList, rows)"));
        assertTrue(hud.contains("require = 1, allow = 1"));
        assertFalse(client.contains("nativeRows.sort("), "Filtering must preserve the final native order");
    }

    @Test void highlightToggleSupportsAllMaterialsAndOptionalManualFocus() throws Exception {
        String configs = Files.readString(root().resolve("src/main/java/ddstweak/config/Configs.java"));
        String screen = Files.readString(root().resolve("src/main/java/ddstweak/gui/DDSTweakConfigScreen.java"));
        String highlights = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryHighlights.java"));
        String client = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryMaterialListClient.java"));
        String row = Files.readString(root().resolve(
                "src/main/java/ddstweak/mixin/integration/schematicinventory/MaterialInventoryRowMixin.java"));
        String entry = Files.readString(root().resolve(
                "src/main/java/ddstweak/mixin/integration/schematicinventory/MaterialListEntryMixin.java"));
        String container = Files.readString(root().resolve(
                "src/main/java/ddstweak/mixin/integration/schematicinventory/ContainerScreenMaterialHighlightMixin.java"));
        String plugin = Files.readString(root().resolve("src/main/java/ddstweak/mixin/DdsTweakMixinConfigPlugin.java"));
        String mixins = Files.readString(root().resolve("src/main/resources/dds-tweak.mixins.json"));
        assertTrue(configs.contains("boolHotkeyed(\"schematicInventoryHighlight\",false,\"\""));
        assertTrue(configs.contains("SCHEMATIC_INVENTORY_HIGHLIGHT,"));
        assertTrue(screen.contains("Configs.Tweaks.SCHEMATIC_INVENTORY_HIGHLIGHT"));
        assertTrue(highlights.contains("SCHEMATIC_INVENTORY_HIGHLIGHT.getBooleanValue()"));
        assertFalse(highlights.contains("Configs.Generic.HIGHLIGHT_BLOCK_IN_INV"));
        assertTrue(row.contains("onMouseClickedImpl"));
        assertTrue(row.contains("selectTarget(entry)"));
        assertTrue(row.contains("click.button() == SDLMouse.SDL_BUTTON_LEFT"));
        assertTrue(row.contains("org.lwjgl.sdl.SDLMouse"));
        assertTrue(client.contains("toggleManual(entry.getStack())"));
        assertTrue(client.contains("!targets.containsKey(entry)"));
        assertTrue(client.contains("shouldHighlightSlot(Minecraft mc, ItemStack stack)"));
        assertTrue(highlights.contains("return target.isEmpty() ? List.copyOf(neededMaterials)"));
        assertTrue(client.contains("static boolean isCurrentList(Minecraft mc)"));
        assertTrue(client.contains("getSelectedSchematicPlacement()"));
        assertTrue(client.contains("selected.getMaterialList()"));
        assertTrue(client.contains("SchematicInventoryHighlights.updateMaterials(mc, ready ? locatorIds : materialIds, neededIds, boundScope)"));
        assertTrue(client.contains("SchematicInventoryHighlights.requests(mc)"));
        assertTrue(client.contains("if (catalog != null && binding != null)"));
        String locationClient = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryHighlights.java"));
        assertTrue(locationClient.contains("encodeNearbyBatches"));
        assertFalse(locationClient.contains("MaterialArea"));
        assertFalse(locationClient.contains("catalog"));
        int targetUpdate = client.indexOf("SchematicInventoryHighlights.updateMaterials(mc, ready ? locatorIds : materialIds, neededIds, boundScope)");
        int locationRequest = client.indexOf("SchematicInventoryHighlights.requests(mc)");
        int bindingResolution = client.indexOf("binding.resolve(placement.getName(), catalog.areas())");
        assertTrue(bindingResolution >= 0 && bindingResolution < targetUpdate);
        assertTrue(targetUpdate < locationRequest);
        assertTrue(client.contains("state.needsHighlight(scope == null ? null : scope.stockScope(), required, stock, now)"));
        assertTrue(client.contains("highlightStates.clear()"));
        assertFalse(client.contains("needsSlotHighlight"));
        assertTrue(client.contains("((NativeAvailability) entry).dds$getNativeAvailable()"));
        assertTrue(client.contains("rememberHighlight(mc, placement, locatorIds)"));
        assertTrue(highlights.contains("insideBoundScope(dimension, pos)"));
        assertTrue(highlights.contains("!insideBoundScope(dimension, other)"));
        assertTrue(highlights.contains("boundScope.contains(dimension, pos.getX(), pos.getY(), pos.getZ())"));
        assertTrue(highlights.contains("target.isEmpty() ? neededMaterials"));
        assertTrue(client.contains("notifyPrepared(mc, list)"));
        String hotkeys = Files.readString(root().resolve("src/main/java/ddstweak/config/Hotkeys.java"));
        String callbacks = Files.readString(root().resolve("src/main/java/ddstweak/config/HotkeyCallbacks.java"));
        assertTrue(hotkeys.contains("hotkey(\"schematicInventoryFocus\",\"LEFT_ALT,F\",KEY)"));
        assertTrue(hotkeys.contains(",SCHEMATIC_INVENTORY_FOCUS"));
        assertTrue(callbacks.contains("SchematicInventoryMaterialListClient.focusFromWorld()"));
        assertTrue(hotkeys.contains("SCHEMATIC_INVENTORY_REFRESH"));
        assertTrue(callbacks.contains("SchematicInventoryMaterialListClient.refreshFromWorld()"));
        assertTrue(screen.contains("c.add(Hotkeys.SCHEMATIC_INVENTORY_REFRESH)"));
        assertTrue(client.contains("SchematicInventoryData.requestMaterialRefresh(mc)"));
        assertTrue(screen.contains("c.add(Hotkeys.SCHEMATIC_INVENTORY_FOCUS)"));
        assertTrue(screen.contains("group(parents,Configs.Tweaks.SCHEMATIC_INVENTORY_HIGHLIGHT,Hotkeys.SCHEMATIC_INVENTORY_FOCUS,Hotkeys.SCHEMATIC_INVENTORY_REFRESH)"));
        assertFalse(screen.contains("group(parents,Configs.Tweaks.SCHEMATIC_INVENTORY_ENABLED,Hotkeys.SCHEMATIC_INVENTORY_REFRESH)"));
        assertTrue(highlights.contains("RayTraceUtils.getGenericTraceNoFluids"));
        assertTrue(highlights.contains("MaterialCache.getInstance().getRequiredBuildItemForState"));
        assertTrue(highlights.contains("mc.player.getMainHandItem()"));
        for (String removed : new String[]{"registerInGameGuiRenderer", "renderFocusHint",
                "onExtractGuiOverlayPost", "updateAim", "focus_hint_"}) {
            assertFalse(highlights.contains(removed), "No continuous crosshair hint: " + removed);
        }
        assertFalse(client.contains("updateAim"), "Resolve aim only when the lock hotkey is pressed");
        assertTrue(highlights.contains("ItemStack candidate = resolveAim(mc)"));
        assertTrue(highlights.contains("MinecraftCompat.overlayMessage(mc, Component.translatable("));
        assertTrue(highlights.contains("dds-tweak.schematic_inventory.target_locked"));
        assertTrue(highlights.contains("dds-tweak.schematic_inventory.target_unlocked"));
        String compat = Files.readString(root().resolve(
                "src/main/java/ddstweak/platform/minecraft/MinecraftCompat.java"));
        assertTrue(compat.contains("minecraft.gui.hud.setOverlayMessage(message,false)"));
        assertTrue(highlights.contains("List<String> ids = enabled() ? List.copyOf(neededMaterials) : List.of()"));
        assertTrue(entry.contains("SchematicInventoryMaterialListClient.NativeAvailability"));
        assertTrue(entry.contains("dds$getNativeAvailable()"));
        assertTrue(entry.contains("@ModifyReturnValue"));
        assertFalse(entry.contains("setReturnValue("));
        assertTrue(container.contains("method = \"extractSlot\""));
        assertTrue(container.contains("method = \"extractWidgetRenderState\""));
        assertTrue(container.contains("method = \"renderSlot\""));
        assertTrue(container.contains("widget.slot()"));
        assertTrue(container.contains("@At(\"RETURN\")"));
        assertTrue(container.contains("instanceof CreativeModeInventoryScreen"));
        assertTrue(container.contains("shouldHighlightSlot"));
        assertTrue(container.contains("isBoundSlot(mc, slot)"));
        assertTrue(highlights.contains("source instanceof BlockEntity entity && isBoundContainer(mc, entity)"));
        String nativeHud = Files.readString(root().resolve(
                "src/main/java/ddstweak/mixin/integration/schematicinventory/MaterialListHudRendererMixin.java"));
        assertTrue(nativeHud.contains("SchematicInventoryMaterialListClient.managesSlotHighlights(Minecraft.getInstance())"));
        assertTrue(nativeHud.contains("ci.cancel()"));
        assertTrue(container.contains("MaterialListHudRenderer.renderOutlinedBox"));
        assertFalse(container.contains("@At(\"TAIL\")"));
        assertFalse(container.contains("graphics.pose().translate"));
        assertFalse(container.contains("@Shadow protected int leftPos"));
        assertTrue(highlights.contains("InventoryStackCounter.collectAll(List.of(stack), contents)"));
        assertTrue(highlights.contains("InventoryQueryWire.encodeNearbyBatches"));
        assertTrue(highlights.contains("SchematicInventoryData.locations(mc)"));
        String integrated = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/IntegratedServerInventoryScanner.java"));
        assertTrue(integrated.contains("request.nearby"));
        assertTrue(integrated.contains("getChunkNow"));
        assertTrue(integrated.contains("NEARBY_RADIUS"));
        assertTrue(integrated.contains("player.level()"));
        assertTrue(integrated.contains("SchematicInventoryStorage.isStorageContainer("));
        assertTrue(integrated.contains("chunks.sort(Comparator.comparingDouble"));
        String fallback = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/LitematicaInventoryQueryProvider.java"));
        assertTrue(fallback.contains("withinNearbyRange"));
        assertTrue(fallback.contains("request.nearby"));
        assertTrue(fallback.contains("SchematicInventoryStorage.isStorageContainer("));
        assertTrue(fallback.contains("chunks.sort(Comparator.comparingDouble"));
        assertTrue(fallback.contains("query.request.nearby ? 5_000_000_000L"));
        String queryClient = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/InventoryQueryClient.java"));
        assertTrue(queryClient.contains("pending.nearby ? NEARBY_TIMEOUT : TIMEOUT"));
        assertTrue(queryClient.contains("NEARBY_TIMEOUT = 65_000_000_000L"));
        String worldRenderer = Files.readString(root().resolve(
                "src/main/java/ddstweak/core/world/overlay/WorldOverlayBlockRenderer.java"));
        assertTrue(worldRenderer.contains("POSITION_COLOR_TRANSLUCENT_NO_DEPTH_NO_CULL"));
        assertTrue(highlights.contains("WorldOverlayBlockRenderer.beginBatch"));
        assertTrue(highlights.contains("batch.addCuboid"));
        assertTrue(highlights.contains("getShape(mc.level, pos)"));
        assertTrue(highlights.contains("ChestBlock.getConnectedDirection"));
        assertTrue(highlights.contains("bounds.minmax(otherBounds)"));
        assertTrue(container.contains("color.withAlpha(.20F)"));
        assertTrue(container.contains("color.withAlpha(.35F)"));
        assertFalse(highlights.contains("renderVisibleBlocks"));
        assertTrue(highlights.contains("location.matches.keySet().stream().noneMatch(indexes::contains)"));
        assertTrue(highlights.contains("screen instanceof AbstractContainerScreen<?>"));
        assertTrue(plugin.contains("ContainerScreenMaterialHighlightMixin"));
        assertTrue(mixins.contains("integration.schematicinventory.ContainerScreenMaterialHighlightMixin"));
        String mini = Files.readString(root().resolve(
                "src/main/java/ddstweak/mixin/integration/schematicinventory/MiniHudMaterialHighlightMixin.java"));
        assertTrue(mixins.contains("integration.schematicinventory.MiniHudMaterialHighlightMixin"));
        assertTrue(mini.contains("renderInventoryStacks"));
        assertTrue(mini.contains("original.call"));
        assertTrue(mini.contains("MC >= 260400"));
        assertTrue(mini.contains("MC < 260100"));
        assertTrue(mini.contains("isLocationContainer(previewData.be())"));
        assertTrue(mini.contains("shouldHighlightSlot"));
        assertTrue(mini.contains("isBoundPreviewSlot(ctx.mc(), previewData.be(), inv, slot)"));
        assertTrue(mini.contains("color.withAlpha(.20F)"));
        assertTrue(mini.contains("color.withAlpha(.35F)"));
        assertTrue(highlights.contains("ids.isEmpty())"));
        assertTrue(client.contains("SchematicInventoryBindingClient.highlight(mc)"));
        assertTrue(client.contains("dds$materialListReady()"));
        assertTrue(client.contains("TaskScheduler.getInstanceClient().hasTask(TaskCountBlocksPlacement.class)"));
        assertTrue(client.contains("list.reCreateMaterialList()"));
        assertTrue(client.contains("if (ready && highlightEnabled)"));
        assertFalse(client.contains("neededIds.addAll(materialIds)"));
        assertTrue(client.contains("new ArrayList<>(stockRequests)"));
        for (String locale : new String[]{"en_us", "zh_cn", "zh_tw"}) {
            String translations = Files.readString(root().resolve(
                    "src/main/resources/assets/dds-tweak/lang/" + locale + ".json"));
            for (String key : new String[]{"name", "prettyName", "comment"})
                assertTrue(translations.contains("dds-tweak.config.tweaks." + key + ".schematicInventoryHighlight"), locale);
            for (String key : new String[]{"name", "prettyName", "comment"}) {
                assertTrue(translations.contains("dds-tweak.config.hotkey." + key + ".schematicInventoryFocus"), locale);
                assertTrue(translations.contains("dds-tweak.config.hotkey." + key + ".schematicInventoryRefresh"), locale);
            }
            assertTrue(translations.contains("dds-tweak.schematic_inventory.refresh_queued"), locale);
            for (String key : new String[]{"target_hint", "target_locked", "target_unlocked", "ready"})
                assertTrue(translations.contains("dds-tweak.schematic_inventory." + key), locale);
            assertFalse(translations.contains("dds-tweak.schematic_inventory.focus_hint_"), locale);
        }
    }

    @Test void ignoredDemandAndPreviewUseNativeIdentity() throws Exception {
        String client = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryMaterialListClient.java"));
        String base = Files.readString(root().resolve(
                "src/main/java/ddstweak/mixin/integration/schematicinventory/MaterialListBaseMixin.java"));
        String highlights = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryHighlights.java"));
        assertTrue(base.contains("ignored.contains(entry)"));
        assertTrue(client.contains("dds$isIgnored(entry)"));
        assertTrue(client.contains("highlightStates.remove(entry)"));
        assertTrue(highlights.contains("isBoundPreviewSlot"));
        assertTrue(highlights.contains("accessor.dds$getFirst()"));
        assertTrue(highlights.contains("accessor.dds$getSecond()"));
        assertFalse(client.contains("Material HUD diagnostic"));
    }

    @Test void qcaCapacityIsReadFromCdaWhenAvailableAndFailsClosedWhenIncompatible() throws Exception {
        String source = Files.readString(root().resolve(
                "src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryQcaCompat.java"));
        assertTrue(source.contains("QuickContainerAccessLease"));
        assertTrue(source.contains("shulkerCapacity"));
        assertTrue(source.contains("if (!qcaPresent) return 27"));
        assertTrue(source.contains("if (capacityMethod == null) return 0"));
    }
}
