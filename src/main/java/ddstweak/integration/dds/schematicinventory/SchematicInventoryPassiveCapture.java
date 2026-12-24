package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialArea;
import ddstweak.feature.materialsupply.MaterialSourceCatalog;
import ddstweak.feature.materialsupply.MaterialSupplyClientAreas;
import ddstweak.mixin.integration.schematicinventory.AbstractContainerMenuAccessor;
import ddstweak.mixin.integration.schematicinventory.CompoundContainerAccessor;
import ddstweak.mixin.integration.schematicinventory.SlotContainerAccessor;
import java.util.Arrays;
import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.NonNullList;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Records only a fully represented physical container after the player opened its menu.
 * 仅记录玩家已打开且菜单完整映射的物理容器，不主动探测未访问的库存。
 */
public final class SchematicInventoryPassiveCapture {
    private SchematicInventoryPassiveCapture() {}

    public static void capture(AbstractContainerMenu menu) {
        Minecraft mc = Minecraft.getInstance();
        if (menu == null || mc.level == null || mc.player == null
                || !SchematicInventoryData.enabled()) return;
        MaterialSourceCatalog catalog = MaterialSupplyClientAreas.snapshot();
        if (catalog == null) return;
        String dimension = mc.level.dimension().identifier().toString();
        List<MaterialArea> areas = catalog.activeAreas(dimension);
        if (areas.isEmpty()) return;

        Map<BlockEntity, Capture> captures = new IdentityHashMap<>();
        NonNullList<Slot> slots = ((AbstractContainerMenuAccessor) menu).dds$getSlots();
        for (Slot slot : slots) {
            Container source = ((SlotContainerAccessor) (Object) slot).dds$getContainer();
            int index = slot.getContainerSlot();
            if (source instanceof CompoundContainer) {
                CompoundContainer compound = (CompoundContainer) source;
                CompoundContainerAccessor accessor = (CompoundContainerAccessor) compound;
                Container first = accessor.dds$getFirst(), second = accessor.dds$getSecond();
                add(captures, first, index, slot.getItem());
                add(captures, second, index - first.getContainerSize(), slot.getItem());
            } else {
                add(captures, source, index, slot.getItem());
            }
        }

        long observedAt = System.nanoTime();
        for (Map.Entry<BlockEntity, Capture> entry : captures.entrySet()) {
            BlockEntity entity = entry.getKey();
            Capture capture = entry.getValue();
            if (mc.level.getBlockEntity(entity.getBlockPos()) != entity) {
                SchematicInventoryData.forget(dimension, entity.getBlockPos().getX(),
                        entity.getBlockPos().getY(), entity.getBlockPos().getZ());
                continue;
            }
            if (!inside(areas, entity.getBlockPos().getX(), entity.getBlockPos().getY(), entity.getBlockPos().getZ()))
                continue;
            if (!capture.complete()) {
                SchematicInventoryData.forget(dimension, entity.getBlockPos().getX(),
                        entity.getBlockPos().getY(), entity.getBlockPos().getZ());
                continue;
            }
            Map<String, Long> counts = new LinkedHashMap<>();
            if (!InventoryStackCounter.collectAll(Arrays.asList(capture.stacks), counts)) {
                SchematicInventoryData.forget(dimension, entity.getBlockPos().getX(),
                        entity.getBlockPos().getY(), entity.getBlockPos().getZ());
                continue;
            }
            SchematicInventoryData.observe(dimension, entity.getBlockPos().getX(),
                    entity.getBlockPos().getY(), entity.getBlockPos().getZ(), counts, SchematicInventorySnapshot.Source.PASSIVE_CACHE, observedAt);
        }
    }

    private static void add(Map<BlockEntity, Capture> captures, Container container, int index, ItemStack stack) {
        if (!(container instanceof BlockEntity entity) || !SchematicInventoryStorage.isStorageContainer(entity)) return;
        int size = container.getContainerSize();
        if (size < 1 || size > 54 || index < 0 || index >= size) return;
        Capture capture = captures.computeIfAbsent(entity, ignored -> new Capture(size));
        capture.add(index, stack);
    }

    private static boolean inside(List<MaterialArea> areas, int x, int y, int z) {
        for (MaterialArea area : areas) {
            if (x >= area.minX && x <= area.maxX && y >= area.minY && y <= area.maxY
                    && z >= area.minZ && z <= area.maxZ) return true;
        }
        return false;
    }

    private static final class Capture {
        final ItemStack[] stacks;
        final BitSet seen;
        boolean invalid;
        Capture(int size) {
            stacks = new ItemStack[size];
            seen = new BitSet(size);
        }
        void add(int index, ItemStack stack) {
            if (seen.get(index)) { invalid = true; return; }
            seen.set(index);
            stacks[index] = stack.copy();
        }
        boolean complete() { return !invalid && seen.cardinality() == stacks.length; }
    }
}
