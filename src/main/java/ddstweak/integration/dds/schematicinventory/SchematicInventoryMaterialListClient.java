package ddstweak.integration.dds.schematicinventory;

//#if MC >= 12111
import ddstweak.config.Configs;
import ddstweak.feature.materialsupply.MaterialArea;
import ddstweak.feature.materialsupply.MaterialSourceCatalog;
import ddstweak.feature.materialsupply.MaterialSupplyClientAreas;
import ddstweak.mixin.integration.schematicinventory.MaterialListPlacementAccessor;
import ddstweak.platform.minecraft.MinecraftCompat;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.gui.GuiMaterialList;
import fi.dy.masa.litematica.materials.MaterialListBase;
import fi.dy.masa.litematica.materials.MaterialListEntry;
import fi.dy.masa.litematica.materials.MaterialListPlacement;
import fi.dy.masa.litematica.materials.MaterialListUtils;
import fi.dy.masa.litematica.scheduler.TaskScheduler;
import fi.dy.masa.litematica.scheduler.tasks.TaskCountBlocksPlacement;
import fi.dy.masa.litematica.world.SchematicWorldHandler;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import fi.dy.masa.malilib.util.StringUtils;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Extends the active native placement material list in both its GUI and HUD.
 * 在原生投影材料列表界面和 HUD 中扩展仓库库存，不写入原生条目的库存字段。
 */
public final class SchematicInventoryMaterialListClient {
    public interface Refresh {
        void dds$refreshInventoryRows();
    }

    public interface NativeAvailability {
        int dds$getNativeAvailable();
    }

    public interface MaterialListReady {
        boolean dds$materialListReady();
        boolean dds$isIgnored(MaterialListEntry entry);
    }
    private static boolean restoredFocus;
    private static MaterialListBase activeList;
    private static GuiMaterialList activeGui;
    private static MaterialListBase hudOwner;
    private static Object hudLevel, hudConnection;
    private static Object level, connection;
    private static long checkedAt;
    private static long hudRevision = 1;
    private static final Map<MaterialListEntry, String> targets = new IdentityHashMap<>();
    private record Availability(int confirmed, String displayed, int hudCount, long required) {}
    private static final Map<MaterialListEntry, SchematicInventoryMaterialCount> publishedStock = new IdentityHashMap<>();
    private static final Map<String, SchematicInventoryMaterialCount> publishedWarehouse = new java.util.HashMap<>();
    private static final Map<String, SchematicInventoryHudFrame.ReadyRow> hudReady = new java.util.HashMap<>();
    private static final Map<MaterialListEntry, Availability> lastAvailable = new IdentityHashMap<>();
    private static final Map<MaterialListEntry, SchematicInventoryHighlightState> highlightStates = new IdentityHashMap<>();
    private static final Set<String> readyNotified = new HashSet<>();
    private static final ThreadLocal<MaterialListEntry> hudEntry = new ThreadLocal<>();
    private static final SchematicInventoryHudFrame<MaterialListEntry> hudFrame = new SchematicInventoryHudFrame<>();
    private static final ThreadLocal<MaterialListBase> hudRendering = new ThreadLocal<>();

    private SchematicInventoryMaterialListClient() {}

    public static SchematicPlacement placement(MaterialListBase list) {
        return list instanceof MaterialListPlacement
                ? ((MaterialListPlacementAccessor) list).dds$getPlacement() : null;
    }

    static String tr(String key, Object... args) {
        return StringUtils.translate("dds-tweak.schematic_inventory." + key, args);
    }

    public static void tick(Minecraft mc) {
        SchematicInventoryHighlights.beginTick();
        if (!Configs.Tweaks.SCHEMATIC_INVENTORY_ENABLED.getBooleanValue()
                || mc.player == null || mc.level == null) {
            clear();
            return;
        }

        GuiMaterialList gui = MinecraftCompat.screen(mc) instanceof GuiMaterialList current ? current : null;
        MaterialListBase rendered = currentHudOwner(mc);
        MaterialListBase list = gui != null ? gui.getMaterialList()
                : rendered != null ? rendered : DataManager.getMaterialList();
        if (gui == null && placement(list) == null) {
            SchematicPlacement selected = DataManager.getSchematicPlacementManager().getSelectedSchematicPlacement();
            if (selected == null && Configs.Tweaks.SCHEMATIC_INVENTORY_HIGHLIGHT.getBooleanValue()) {
                var saved = SchematicInventoryBindingClient.highlight(mc);
                if (saved != null) selected = DataManager.getSchematicPlacementManager().getAllSchematicsPlacements()
                        .stream().filter(candidate -> saved.placement().equals(candidate.getHashId())).findFirst().orElse(null);
            }
            list = selected == null ? null : selected.getMaterialList();
        }
        if (list == null || placement(list) == null) {
            clear();
            return;
        }
        boolean hudActive = list.getHudRenderer().getShouldRenderCustom()
                && (MinecraftCompat.screen(mc) == null || list.getHudRenderer().shouldRenderInGuis());
        if (gui == null && !hudActive && !Configs.Tweaks.SCHEMATIC_INVENTORY_HIGHLIGHT.getBooleanValue()) {
            if (MinecraftCompat.screen(mc) instanceof AbstractContainerScreen<?>
                    && activeList == list && level == mc.level && connection == mc.getConnection()) {
                SchematicInventoryData.pauseMaterialDemand();
                return;
            }
            clear();
            return;
        }

        if (activeList != list || level != mc.level || connection != mc.getConnection()) {
            clear();
            activeList = list;
            level = mc.level;
            connection = mc.getConnection();
        }
        activeGui = gui;
        long now = System.nanoTime();
        if (checkedAt != 0 && now - checkedAt < 500_000_000L) return;
        checkedAt = now;

        SchematicPlacement placement = placement(list);
        MaterialSourceCatalog catalog = MaterialSupplyClientAreas.snapshot();
        SchematicInventoryBindingClient.reconcile(mc, catalog);
        SchematicInventoryBinding binding = SchematicInventoryBindingClient.get(mc, placement.getHashId());

        // Keep full stock identities for the native list; exclude ignored entries from locator demand.
        // 库存仍供原生列表使用，定位需求排除忽略项。
        targets.clear();
        TreeSet<String> ids = new TreeSet<>(), locatorIds = new TreeSet<>();
        for (MaterialListEntry entry : list.getMaterialsAll()) {
            ItemStack stack = entry.getStack();
            if (stack.isEmpty()) continue;
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            targets.put(entry, id);
            ids.add(id);
            if (!((MaterialListReady) list).dds$isIgnored(entry)) locatorIds.add(id);
        }
        boolean highlightEnabled = Configs.Tweaks.SCHEMATIC_INVENTORY_HIGHLIGHT.getBooleanValue();
        var saved = highlightEnabled ? SchematicInventoryBindingClient.highlight(mc) : null;
        boolean samePlacement = saved != null && saved.placement().equals(placement.getHashId());
        boolean ready = !ids.isEmpty() || ((MaterialListReady) list).dds$materialListReady();
        if (!ready && SchematicWorldHandler.getSchematicWorld() != null
                && !TaskScheduler.getInstanceClient().hasTask(TaskCountBlocksPlacement.class)) {
            // A deserialized Litematica list restores settings, but does not schedule a count.
            // 原生投影列表反序列化只恢复设置，未自动启动计数任务。
            list.reCreateMaterialList();
        }
        Set<String> materialIds = ready ? ids : samePlacement ? Set.copyOf(saved.materials()) : Set.of();
        List<InventoryQueryWire.Request> stockRequests = List.of();
        if (catalog != null && binding != null) {
            try {
                SchematicInventoryBinding.Resolution resolved =
                        binding.resolve(placement.getName(), catalog.areas());
                if (resolved.status == SchematicInventoryBinding.Status.READY) {
                    List<String> scope = new ArrayList<>();
                    for (MaterialArea area : resolved.areas) scope.add(area.id);
                    stockRequests = InventoryQueryWire.encodeBatches(
                            catalog.areas(), scope, new ArrayList<>(new TreeSet<>(materialIds)));
                }
            } catch (IllegalArgumentException ignored) {
                // Invalid binding must not suppress independent nearby discovery.
            }
        }
        InventoryQueryWire.Request boundScope = stockRequests.isEmpty() ? null : stockRequests.get(0);
        MaterialListUtils.updateAvailableCounts(list.getMaterialsAll(), mc.player);
        Map<String, InventoryQueryWire.Request> stockByItem = new java.util.HashMap<>();
        for (InventoryQueryWire.Request request : stockRequests)
            for (String id : request.targets) stockByItem.put(id, request);
        Set<String> neededIds = new TreeSet<>();
        boolean validDemand = SchematicInventoryData.validMaterialDemand(mc);
        if (!validDemand) hudReady.clear();
        if (!highlightEnabled || !validDemand) highlightStates.clear();
        highlightStates.keySet().retainAll(targets.keySet());
        // Saved IDs can prefetch stock, but cannot prove a shortage without native counts.
        // 持久化物品 ID 只预取库存；未取得原生数量之前不定位缺料。
        if (ready && highlightEnabled) {
            for (MaterialListEntry entry : list.getMaterialsAll()) {
                String id = targets.get(entry);
                if (id == null || ((MaterialListReady) list).dds$isIgnored(entry)) {
                    highlightStates.remove(entry);
                    continue;
                }
                long required = requiredCount(list, entry);
                int nativeAvailable = Math.max(0, ((NativeAvailability) entry).dds$getNativeAvailable());
                InventoryQueryWire.Request scope = stockByItem.get(id);
                SchematicInventoryMaterialCount stock = SchematicInventoryData.materialCount(
                        mc, scope, id, nativeAvailable);
                var state = highlightStates.computeIfAbsent(entry, ignored -> new SchematicInventoryHighlightState());
                if (state.needsHighlight(scope == null ? null : scope.stockScope(), required, stock, now))
                    neededIds.add(id);
            }
        }
        SchematicInventoryHighlights.updateMaterials(mc, ready ? locatorIds : materialIds, neededIds, boundScope);
        if (highlightEnabled && !restoredFocus && (ready || samePlacement)) {
            if (samePlacement) SchematicInventoryHighlights.restoreFocus(saved.focus());
            restoredFocus = true;
        }
        if (highlightEnabled && ready) rememberHighlight(mc, placement, locatorIds);
        if (!highlightEnabled) restoredFocus = false;

        // Confirm bound stock before searching for nearby supplies on initial demand.
        // 首次需求先确认绑定库存，再查找附近缺料。
        List<InventoryQueryWire.Request> requests = new ArrayList<>(stockRequests);
        try {
            requests.addAll(SchematicInventoryHighlights.requests(mc));
        } catch (IllegalArgumentException ignored) {
            // Invalid nearby location demand must not break the native material list.
        }
        SchematicInventoryData.setMaterialDemand(mc, requests);

        // Publish one view per tick; native GUI and HUD must never read different scan generations.
        // 每轮统一发布，避免两处渲染分别读取不同批次或新鲜度边界。
        publishedStock.clear();
        publishedWarehouse.clear();
        hudReady.keySet().retainAll(locatorIds);
        String hudScope = boundScope == null ? null : boundScope.stockScope();
        for (MaterialListEntry entry : list.getMaterialsAll()) {
            String id = targets.get(entry);
            if (id == null) continue;
            SchematicInventoryMaterialCount warehouse = publishedWarehouse.computeIfAbsent(id,
                    key -> SchematicInventoryData.materialCount(mc, stockByItem.get(key), key, 0));
            SchematicInventoryMaterialCount value = warehouse.withNativeAvailable(
                    Math.max(0, ((NativeAvailability) entry).dds$getNativeAvailable()));
            publishedStock.put(entry, value);
            long required = requiredCount(list, entry);
            if (locatorIds.contains(id)) {
                var row = SchematicInventoryHudFrame.ReadyRow.update(hudReady.get(id), hudScope, value, required, now);
                if (row == null) hudReady.remove(id);
                else hudReady.put(id, row);
            }
        }

        // Sample the complete return chain only after all stock entries have been published.
        // 完整发布库存后再读取返回链，使第三方数量变化也能刷新界面与 HUD。
        boolean active = isActive(mc);
        Map<MaterialListEntry, Availability> available = new IdentityHashMap<>();
        for (var stock : publishedStock.entrySet()) {
            MaterialListEntry entry = stock.getKey();
            SchematicInventoryMaterialCount value = stock.getValue();
            int confirmed = active ? entry.getCountAvailable() : value.availableForNativeList();
            String original = String.valueOf(confirmed);
            String displayed = active ? displayAvailable(value, confirmed, original) : original;
            available.put(entry, new Availability(confirmed, displayed, value.availableForHud(confirmed, true),
                    requiredCount(list, entry)));
        }
        if (lastAvailable.size() != available.size() || available.entrySet().stream().anyMatch(
                e -> !java.util.Objects.equals(lastAvailable.get(e.getKey()), e.getValue()))) {
            lastAvailable.clear();
            lastAvailable.putAll(available);
            hudRevision++;
            refreshGui(gui);
        }
        notifyPrepared(mc, list);
    }

    public static int available(MaterialListEntry entry, int current) {
        if (current < 0 || !isActive(Minecraft.getInstance())) return current;
        SchematicInventoryMaterialCount value = publishedStock.get(entry);
        if (value == null) return current;
        return value.availableForNativeList(current);
    }

    public static String displayAvailable(MaterialListEntry entry, String original) {
        if (entry == null || !isActive(Minecraft.getInstance())) return original;
        SchematicInventoryMaterialCount value = publishedStock.get(entry);
        if (value == null || value.status == SchematicInventoryMaterialCount.Status.COMPLETE
                || value.status == SchematicInventoryMaterialCount.Status.UNKNOWN) return original;
        return displayAvailable(value, entry.getCountAvailable(), original);
    }

    private static String displayAvailable(SchematicInventoryMaterialCount value, int current, String original) {
        String label = value.unconfirmedDisplayLabel(current);
        if (label == null) return original;
        return (value.status == SchematicInventoryMaterialCount.Status.PARTIAL ? "§e" : "§7") + label;
    }

    private static boolean samePlacement(MaterialListBase list) {
        SchematicPlacement owner = placement(list);
        SchematicPlacement active = placement(activeList);
        return owner != null && active != null && owner.getHashId().equals(active.getHashId());
    }

    private static MaterialListBase currentHudOwner(Minecraft mc) {
        if (hudOwner != null && hudLevel == mc.level && hudConnection == mc.getConnection()
                && hudOwner.getHudRenderer().getShouldRenderCustom()
                && DataManager.getSchematicPlacementManager().getAllSchematicsPlacements().contains(placement(hudOwner)))
            return hudOwner;
        hudOwner = null;
        hudLevel = hudConnection = null;
        return null;
    }

    private static boolean extendsHud(MaterialListBase list) {
        return !publishedWarehouse.isEmpty() && isActive(Minecraft.getInstance()) && samePlacement(list);
    }

    public static long hudRevision(MaterialListBase list) {
        return extendsHud(list) ? hudRevision : 0;
    }

    private static SchematicInventoryMaterialCount hudStock(MaterialListBase list, MaterialListEntry entry) {
        if (!extendsHud(list)) return null;
        SchematicInventoryMaterialCount value = publishedStock.get(entry);
        if (value != null) return value;
        // Native HUD and GUI may own distinct entries for the same placement.
        // HUD 与 GUI 可能各自持有同一投影的不同条目，按物品 ID 共享仓库观测。
        String id = BuiltInRegistries.ITEM.getKey(entry.getStack().getItem()).toString();
        SchematicInventoryMaterialCount warehouse = publishedWarehouse.get(id);
        return warehouse == null ? null : warehouse.withNativeAvailable(
                Math.max(0, ((NativeAvailability) entry).dds$getNativeAvailable()));
    }

    public static List<MaterialListEntry> hudMissingRows(MaterialListBase list, List<MaterialListEntry> nativeRows) {
        if (!SchematicInventoryData.enabled()) return nativeRows;
        if (placement(list) == null) return nativeRows;
        // Preserve native order before limiting rows; never cache a filtered list across frames.
        // 先保留原生排序再截取行数；筛选结果不能跨帧复用。
        int maxLines = fi.dy.masa.litematica.config.Configs.InfoOverlays.MATERIAL_LIST_HUD_MAX_LINES.getIntegerValue();
        long now = System.nanoTime();
        return hudFrame.select(nativeRows, maxLines, entry -> {
            SchematicInventoryMaterialCount value = hudStock(list, entry);
            int current = entry.getCountAvailable();
            int available = value == null ? current : value.availableForHud(current, publishedStock.containsKey(entry));
            long required = requiredCount(list, entry);
            if (value != null && value.status == SchematicInventoryMaterialCount.Status.STALE) {
                var row = hudReady.get(BuiltInRegistries.ITEM.getKey(entry.getStack().getItem()).toString());
                if (row != null && row.holds(value, required, now)) return 0L;
            }
            return required - available;
        });
    }

    public static int hudFormattedCount(int original) {
        return hudFrame.count(hudEntry.get(), original);
    }

    public static void beginHudRender(MaterialListBase list) {
        hudFrame.clear();
        hudRendering.set(list);
        hudEntry.remove();
        Minecraft mc = Minecraft.getInstance();
        if (placement(list) != null && mc.level != null && mc.player != null
                && list.getHudRenderer().getShouldRenderCustom()) {
            hudOwner = list;
            hudLevel = mc.level;
            hudConnection = mc.getConnection();
        }
    }

    public static void trackHudEntry(MaterialListEntry entry) {
        if (hudRendering.get() != null) hudEntry.set(entry);
    }

    public static String hudStatusSuffix() {
        MaterialListEntry entry = hudEntry.get();
        MaterialListBase list = hudRendering.get();
        if (list == null || entry == null) return "";
        SchematicInventoryMaterialCount value = hudStock(list, entry);
        if (value == null) return "";
        return switch (value.status) {
            case PARTIAL -> " §e(" + tr("hud.partial", value.confirmedWarehouse) + ")§r";
            case STALE, HISTORICAL -> " §7(" + tr("hud.historical", value.historicalWarehouse) + ")§r";
            default -> "";
        };
    }

    public static void clearHudEntry() {
        hudFrame.clear();
        hudEntry.remove();
        hudRendering.remove();
    }

    public static boolean managesSlotHighlights(Minecraft mc) {
        return Configs.Tweaks.SCHEMATIC_INVENTORY_HIGHLIGHT.getBooleanValue() && isCurrentList(mc);
    }

    public static boolean shouldHighlightSlot(Minecraft mc, ItemStack stack) {
        return managesSlotHighlights(mc) && SchematicInventoryHighlights.matchesSlot(stack);
    }

    public static boolean selectTarget(MaterialListEntry entry) {
        Minecraft mc = Minecraft.getInstance();
        if (entry == null || !Configs.Tweaks.SCHEMATIC_INVENTORY_HIGHLIGHT.getBooleanValue()
                || !isCurrentList(mc) || !targets.containsKey(entry)
                || ((MaterialListReady) activeList).dds$isIgnored(entry)) return false;
        boolean focused = SchematicInventoryHighlights.toggleManual(entry.getStack());
        rememberFocus(mc);
        MinecraftCompat.overlayMessage(mc, Component.translatable(
                focused ? "dds-tweak.schematic_inventory.target_locked"
                        : "dds-tweak.schematic_inventory.target_unlocked",
                entry.getStack().getHoverName()));
        return true;
    }

    private static long requiredCount(MaterialListBase list, MaterialListEntry entry) {
        return Math.max(0L, list.getMultiplier() == 1 ? entry.getCountMissing()
                : (long) entry.getCountTotal() * list.getMultiplier());
    }

    private static void notifyPrepared(Minecraft mc, MaterialListBase list) {
        if (MinecraftCompat.screen(mc) != null) return;
        ItemStack target = SchematicInventoryHighlights.target();
        if (target.isEmpty()) return;
        String id = BuiltInRegistries.ITEM.getKey(target.getItem()).toString();
        if (readyNotified.contains(id)) return;
        MaterialListEntry entry = null;
        for (MaterialListEntry candidate : list.getMaterialsAll()) {
            if (id.equals(targets.get(candidate)) && !((MaterialListReady) list).dds$isIgnored(candidate)) {
                entry = candidate;
                break;
            }
        }
        if (entry == null) return;
        long required = requiredCount(list, entry);
        if (required <= 0) return;
        int nativeAvailable = ((NativeAvailability) entry).dds$getNativeAvailable();
        SchematicInventoryMaterialCount stock = SchematicInventoryData.materialCount(mc, id, nativeAvailable);
        if (stock.warehouseCompletesRequirement(required)) {
            readyNotified.add(id);
            MinecraftCompat.overlayMessage(mc, Component.translatable(
                    "dds-tweak.schematic_inventory.ready", entry.getStack().getHoverName()));
        }
    }

    public static boolean extendsList(MaterialListBase list) {
        return !targets.isEmpty() && isActive(Minecraft.getInstance()) && samePlacement(list);
    }

    public static boolean refreshFromWorld() {
        Minecraft mc = Minecraft.getInstance();
        if (!SchematicInventoryData.enabled() || mc.player == null || mc.level == null
                || MinecraftCompat.screen(mc) != null) return false;
        // Refresh demand against the current placement and nearby centre before scheduling.
        checkedAt = 0;
        tick(mc);
        if (!isCurrentList(mc) || !SchematicInventoryData.requestMaterialRefresh(mc)) return false;
        MinecraftCompat.overlayMessage(mc, Component.translatable("dds-tweak.schematic_inventory.refresh_queued"));
        return true;
    }

    public static boolean focusFromWorld() {
        Minecraft mc = Minecraft.getInstance();
        if (!isCurrentList(mc) || !SchematicInventoryHighlights.focusFromWorld(mc)) return false;
        rememberFocus(mc);
        return true;
    }

    private static void rememberFocus(Minecraft mc) {
        SchematicPlacement placement = placement(activeList);
        if (placement != null) rememberHighlight(mc, placement, SchematicInventoryHighlights.materialIds());
    }

    private static void rememberHighlight(Minecraft mc, SchematicPlacement placement, Set<String> ids) {
        try {
            SchematicInventoryBindingClient.rememberHighlight(mc, new SchematicInventoryBindingStore.Highlight(
                    placement.getHashId(), List.copyOf(ids), SchematicInventoryHighlights.focusId()));
        } catch (IllegalArgumentException ignored) {
            // Oversized material lists remain usable in memory.
        }
    }

    static boolean isCurrentList(Minecraft mc) {
        if (activeList == null || mc.player == null || mc.level != level || mc.getConnection() != connection
                || !Configs.Tweaks.SCHEMATIC_INVENTORY_ENABLED.getBooleanValue()) return false;
        if (MinecraftCompat.screen(mc) instanceof GuiMaterialList gui)
            return gui.getMaterialList() == activeList;
        if (DataManager.getMaterialList() == activeList || hudOwner == activeList && currentHudOwner(mc) == activeList) return true;
        SchematicPlacement selected = DataManager.getSchematicPlacementManager().getSelectedSchematicPlacement();
        if (selected != null) return selected.getMaterialList() == activeList;
        return DataManager.getSchematicPlacementManager().getAllSchematicsPlacements().contains(placement(activeList));
    }

    private static boolean isActive(Minecraft mc) {
        if (!isCurrentList(mc)) return false;
        if (MinecraftCompat.screen(mc) instanceof GuiMaterialList) return true;
        return activeList.getHudRenderer().getShouldRenderCustom()
                && (MinecraftCompat.screen(mc) == null || activeList.getHudRenderer().shouldRenderInGuis());
    }

    private static void refreshGui(GuiMaterialList gui) {
        if (gui != null) ((Refresh) gui).dds$refreshInventoryRows();
    }

    private static void clear() {
        SchematicInventoryHighlights.clear();
        MaterialListBase previous = activeList;
        GuiMaterialList previousGui = activeGui;
        activeList = null;
        activeGui = null;
        hudFrame.clear();
        hudEntry.remove();
        hudRendering.remove();
        level = connection = null;
        checkedAt = 0;
        restoredFocus = false;
        boolean hadExtension = !targets.isEmpty();
        readyNotified.clear();
        targets.clear();
        lastAvailable.clear();
        hudReady.clear();
        publishedStock.clear();
        publishedWarehouse.clear();
        hudRevision++;
        highlightStates.clear();
        if (previous != null) {
            SchematicInventoryData.pauseMaterialDemand();
            if (hadExtension) {
                previous.refreshPreFilteredList();
                previous.recreateFilteredList();
                refreshGui(previousGui);
            }
        }
    }
}
//#else
//$$ public final class SchematicInventoryMaterialListClient {}
//#endif
