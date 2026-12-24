package ddstweak.integration.dds.schematicinventory;

//#if MC >= 12111
import ddstweak.core.world.overlay.WorldOverlayBlockRenderer;
import fi.dy.masa.litematica.materials.MaterialCache;
import fi.dy.masa.litematica.util.RayTraceUtils;
import fi.dy.masa.litematica.world.SchematicWorldHandler;
import net.minecraft.network.chat.Component;
import ddstweak.core.world.overlay.WorldOverlayManager;
import ddstweak.platform.minecraft.MinecraftCompat;
import fi.dy.masa.malilib.util.data.Color4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import ddstweak.mixin.integration.schematicinventory.CompoundContainerAccessor;
import ddstweak.mixin.integration.schematicinventory.SlotContainerAccessor;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import java.util.Collections;
import java.util.HashSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
//
/**
 * Locates shortages outside bound storage and uses the same shortage set for slots.
 */
public final class SchematicInventoryHighlights {
    private static final double RANGE_SQUARED = 64.0 * 64.0;
    private static final Color4f GREEN = new Color4f(.35F, .85F, .35F, 1F);
    private static boolean registered;
    private static ItemStack target = ItemStack.EMPTY;
    private static Set<String> materials = Set.of(), neededMaterials = Set.of();
    private static InventoryQueryWire.Request boundScope;
    private static Item nestedTarget;
    private static final Map<ItemStack, Boolean> nestedMatches = new IdentityHashMap<>();

    private SchematicInventoryHighlights() {}

    static void beginTick() {
        nestedMatches.clear();
        nestedTarget = null;
        if (!enabled()) clear();
    }

    private static boolean enabled() {
        return SchematicInventoryData.enabled()
                && ddstweak.config.Configs.Tweaks.SCHEMATIC_INVENTORY_HIGHLIGHT.getBooleanValue();
    }

    static void clear() {
        target = ItemStack.EMPTY;
        materials = neededMaterials = Set.of();
        boundScope = null;
        nestedTarget = null;
        nestedMatches.clear();
    }

    /** Toggle an optional single-material focus; clearing it restores all-material highlighting. */
    static boolean toggleManual(ItemStack stack) {
        if (!enabled() || !isMaterial(stack)) return false;
        if (!target.isEmpty() && target.getItem() == stack.getItem()) {
            target = ItemStack.EMPTY;
            return false;
        }
        target = stack.copyWithCount(1);
        return true;
    }

    static void restoreFocus(String id) {
        if (id == null || !materials.contains(id) || !target.isEmpty()) return;
        for (Item item : BuiltInRegistries.ITEM) {
            if (id.equals(BuiltInRegistries.ITEM.getKey(item).toString())) {
                target = new ItemStack(item);
                return;
            }
        }
    }

    static Set<String> materialIds() { return materials; }

    static String focusId() {
        return target.isEmpty() ? null : id(target);
    }

    static ItemStack target() {
        return enabled() ? target : ItemStack.EMPTY;
    }

    static List<String> highlightIds() {
        if (!enabled()) return List.of();
        return target.isEmpty() ? List.copyOf(neededMaterials)
                : neededMaterials.contains(id(target)) ? List.of(id(target)) : List.of();
    }

    static void updateMaterials(Minecraft mc, Set<String> items, Set<String> neededIds,
                                InventoryQueryWire.Request scope) {
        if (!enabled() || mc == null || mc.level == null) {
            clear();
            return;
        }
        if (!registered) {
            WorldOverlayManager.initialize();
            WorldOverlayManager.registerLayer("schematic_inventory_locations", 80, SchematicInventoryHighlights::render);
            registered = true;
        }
        materials = Collections.unmodifiableSet(new TreeSet<>(items));
        neededMaterials = Collections.unmodifiableSet(new TreeSet<>(neededIds));
        boundScope = scope;
        if (!target.isEmpty() && !materials.contains(id(target))) target = ItemStack.EMPTY;
    }

    static List<InventoryQueryWire.Request> requests(Minecraft mc) {
        List<String> ids = enabled() ? List.copyOf(neededMaterials) : List.of();
        if (mc == null || mc.level == null || mc.player == null || ids.isEmpty())
            return List.of();
        BlockPos center = mc.player.blockPosition();
        return InventoryQueryWire.encodeNearbyBatches(mc.level.dimension().identifier().toString(),
                center.getX() >> 4, center.getY() >> 4, center.getZ() >> 4, ids);
    }
    private static boolean isMaterial(ItemStack stack) {
        return !stack.isEmpty() && materials.contains(id(stack));
    }

    private static ItemStack resolveAim(Minecraft mc) {
        if (!enabled() || materials.isEmpty() || mc.player == null || mc.level == null
                || MinecraftCompat.screen(mc) != null) return ItemStack.EMPTY;
        var trace = RayTraceUtils.getGenericTraceNoFluids(mc.level, mc.player, 8.0);
        if (trace != null) {
            var world = trace.getHitType() == RayTraceUtils.RayTraceWrapper.HitType.SCHEMATIC_BLOCK
                    ? SchematicWorldHandler.getSchematicWorld() : mc.level;
            if (world != null) {
                BlockPos pos = trace.getBlockHitResult().getBlockPos();
                ItemStack stack = MaterialCache.getInstance().getRequiredBuildItemForState(world.getBlockState(pos), world, pos);
                if (isMaterial(stack)) return stack;
            }
        }
        ItemStack held = mc.player.getMainHandItem();
        return isMaterial(held) ? held : ItemStack.EMPTY;
    }

    static boolean focusFromWorld(Minecraft mc) {
        if (!enabled() || MinecraftCompat.screen(mc) != null) return false;
        ItemStack candidate = resolveAim(mc);
        if (candidate.isEmpty()) candidate = target;
        if (!isMaterial(candidate)) return false;
        boolean locked = toggleManual(candidate);
        MinecraftCompat.overlayMessage(mc, Component.translatable(
                locked ? "dds-tweak.schematic_inventory.target_locked"
                        : "dds-tweak.schematic_inventory.target_unlocked", candidate.getHoverName()));
        return true;
    }

    private static boolean worldOverlayVisible(Minecraft mc) {
        Object screen = MinecraftCompat.screen(mc);
        return screen == null || screen instanceof AbstractContainerScreen<?>;
    }

    private static void render() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !enabled() || !worldOverlayVisible(mc)) return;
        Set<String> ids = new HashSet<>(highlightIds());
        if (ids.isEmpty()) return;
        List<SchematicInventorySnapshot> snapshots = SchematicInventoryData.locations(mc);
        if (snapshots.isEmpty()) return;

        String dimension = mc.level.dimension().identifier().toString();
        Vec3 origin = mc.player.position();
        Set<BlockPos> positions = new LinkedHashSet<>();
        for (SchematicInventorySnapshot snapshot : snapshots) {
            Set<Integer> indexes = new HashSet<>();
            for (int i = 0; i < snapshot.request.targets.size(); i++)
                if (ids.contains(snapshot.request.targets.get(i))) indexes.add(i);
            if (indexes.isEmpty()) continue;

            for (InventoryQueryWire.Location location : snapshot.locations) {
                if (!dimension.equals(location.dimension)
                        || location.matches.keySet().stream().noneMatch(indexes::contains)
                        || SchematicInventoryData.disprovesLocation(location, ids, snapshot)) continue;
                BlockPos pos = new BlockPos(location.x, location.y, location.z);
                if (insideBoundScope(dimension, pos) || origin.distanceToSqr(Vec3.atCenterOf(pos)) > RANGE_SQUARED
                        || !(mc.level.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) instanceof LevelChunk)
                        || !isLocationContainer(mc.level.getBlockEntity(pos))) continue;
                positions.add(pos);
            }
        }

        if (positions.isEmpty()) return;
        Set<BlockPos> rendered = new HashSet<>();
        try (WorldOverlayBlockRenderer.Batch batch = WorldOverlayBlockRenderer.beginBatch()) {
            for (BlockPos pos : positions) {
                if (!rendered.add(pos)) continue;
                AABB bounds = containerBounds(mc, pos);
                if (bounds == null) continue;
                BlockPos other = connectedChest(mc, pos);
                if (other != null && !insideBoundScope(dimension, other)) {
                    AABB otherBounds = containerBounds(mc, other);
                    if (otherBounds != null) {
                        rendered.add(other);
                        bounds = bounds.minmax(otherBounds);
                    }
                }
                bounds = bounds.inflate(.002);
                batch.addCuboid(bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ,
                        GREEN.withAlpha(.12F), GREEN.withAlpha(.70F), 2.0F);
            }
            batch.draw();
        }
    }

    private static boolean insideBoundScope(String dimension, BlockPos pos) {
        return boundScope != null && boundScope.contains(dimension, pos.getX(), pos.getY(), pos.getZ());
    }

    public static boolean isBoundContainer(Minecraft mc, BlockEntity entity) {
        return mc.level != null && isLocationContainer(entity)
                && isLocationContainer(mc.level.getBlockEntity(entity.getBlockPos()))
                && insideBoundScope(mc.level.dimension().identifier().toString(), entity.getBlockPos());
    }

    /**
     * Resolve each preview slot against its physical storage half, not the aimed block alone.
     * 预览按槽位所属的物理半箱过滤，而不是按准星指向的整箱过滤。
     */
    public static boolean isBoundPreviewSlot(Minecraft mc, BlockEntity entity, Container inventory, int index) {
        if (boundScope == null || mc.level == null) return false;
        if (inventory instanceof CompoundContainer compound) {
            CompoundContainerAccessor accessor = (CompoundContainerAccessor) compound;
            Container first = accessor.dds$getFirst();
            Container source = index < first.getContainerSize() ? first : accessor.dds$getSecond();
            if (source instanceof BlockEntity physical && isLocationContainer(physical))
                return isBoundContainer(mc, physical);
        }
        if (!isLocationContainer(entity)) return false;
        BlockPos pos = entity.getBlockPos();
        BlockPos other = connectedChest(mc, pos);
        if (other != null && inventory.getContainerSize() == 54) {
            String dimension = mc.level.dimension().identifier().toString();
            // MaLiLib combines the right half first, then the left, on all supported versions.
            // 五个支持版本的 MaLiLib 均按右半箱、左半箱的顺序组合。
            boolean right = mc.level.getBlockState(pos).getValue(ChestBlock.TYPE) == ChestType.RIGHT;
            return insideBoundScope(dimension, (index < 27) == right ? pos : other);
        }
        return isBoundContainer(mc, entity);
    }

    public static boolean isBoundSlot(Minecraft mc, Slot slot) {
        Container source = ((SlotContainerAccessor) (Object) slot).dds$getContainer();
        if (source instanceof CompoundContainer compound) {
            CompoundContainerAccessor accessor = (CompoundContainerAccessor) compound;
            Container first = accessor.dds$getFirst();
            source = slot.getContainerSlot() < first.getContainerSize() ? first : accessor.dds$getSecond();
        }
        if (source instanceof BlockEntity entity && isBoundContainer(mc, entity)) return true;
        if (boundScope == null || mc.level == null) return false;
        return SchematicInventoryMenuObservation.isBoundSlot(mc, slot, boundScope);
    }

    public static boolean isLocationContainer(BlockEntity entity) {
        return SchematicInventoryStorage.isStorageContainer(entity);
    }

    private static AABB containerBounds(Minecraft mc, BlockPos pos) {
        var shape = mc.level.getBlockState(pos).getShape(mc.level, pos);
        return shape.isEmpty() ? null : shape.bounds().move(pos.getX(), pos.getY(), pos.getZ());
    }

    private static BlockPos connectedChest(Minecraft mc, BlockPos pos) {
        BlockState state = mc.level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChestBlock) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE)
            return null;
        BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
        if (!(mc.level.getChunk(other.getX() >> 4, other.getZ() >> 4, ChunkStatus.FULL, false) instanceof LevelChunk)
                || !(mc.level.getBlockEntity(other) instanceof ChestBlockEntity)) return null;
        BlockState neighbor = mc.level.getBlockState(other);
        if (neighbor.getBlock() != state.getBlock() || neighbor.getValue(ChestBlock.TYPE) == ChestType.SINGLE
                || neighbor.getValue(ChestBlock.TYPE) == state.getValue(ChestBlock.TYPE)
                || neighbor.getValue(ChestBlock.FACING) != state.getValue(ChestBlock.FACING)
                || !other.relative(ChestBlock.getConnectedDirection(neighbor)).equals(pos)) return null;
        return other;
    }

    public static Color4f highlightColor() {
        return GREEN;
    }

    static boolean matchesSlot(ItemStack stack) {
        if (!enabled() || stack.isEmpty() || neededMaterials.isEmpty()) return false;
        Set<String> ids = target.isEmpty() ? neededMaterials
                : neededMaterials.contains(id(target)) ? Set.of(id(target)) : Set.of();
        if (ids.isEmpty()) return false;
        if (ids.contains(id(stack))) return true;
        Map<String, Long> contents = new HashMap<>();
        return InventoryStackCounter.collectAll(List.of(stack), contents)
                && contents.keySet().stream().anyMatch(ids::contains);
    }

    public static boolean matchesNested(ItemStack stack, ItemStack reference) {
        if (!enabled() || reference.isEmpty()) return false;
        if (nestedTarget != reference.getItem()) {
            nestedTarget = reference.getItem();
            nestedMatches.clear();
        }
        if (nestedMatches.size() >= 512) nestedMatches.clear();
        return nestedMatches.computeIfAbsent(stack, key -> InventoryStackCounter.containsNestedItem(
                key, reference, SchematicInventoryQcaCompat.shulkerCapacity()));
    }

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
}
//#else
//$$ public final class SchematicInventoryHighlights {}
//#endif
