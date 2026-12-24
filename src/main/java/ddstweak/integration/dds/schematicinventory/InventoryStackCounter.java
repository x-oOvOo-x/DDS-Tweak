package ddstweak.integration.dds.schematicinventory;

import net.minecraft.world.item.ItemStack;
//#if MC>=12111
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
//#if MC>=260102
//$$ import net.minecraft.world.item.ItemStackTemplate;
//#endif
//#endif
import java.util.Map;

/**
 * Read-only vanilla container expansion shared by passive and integrated-server sources.
 * 被动缓存与单人扫描共用同一套只读潜影盒/收纳袋展开逻辑。
 */
public final class InventoryStackCounter {
    private InventoryStackCounter() {}

    public static boolean collectAll(Iterable<ItemStack> stacks, Map<String, Long> counts) {
        return collectAll(stacks, counts, SchematicInventoryQcaCompat.shulkerCapacity());
    }

    static boolean collectAll(Iterable<ItemStack> stacks, Map<String, Long> counts, int shulkerSlots) {
        //#if MC>=12111
        try {
            Counter counter = new Counter(counts, shulkerSlots);
            for (ItemStack stack : stacks) if (!counter.visit(stack, 1L, 0, true)) return false;
            return true;
        } catch (ArithmeticException error) {
            return false;
        }
        //#else
        //$$ return false;
        //#endif
    }

    /**
     * A physical scan may report a verified lower bound even if one outer stack is unreadable.
     * Failed stacks never contribute their partially accumulated counts; the shared entry budget still applies.
     */
    static boolean collectReadable(Iterable<ItemStack> stacks, Map<String, Long> counts) {
        //#if MC>=12111
        return collectReadable(stacks, counts, SchematicInventoryQcaCompat.shulkerCapacity());
        //#else
        //$$ return false;
        //#endif
    }

    //#if MC>=12111
    static boolean collectReadable(Iterable<ItemStack> stacks, Map<String, Long> counts, int shulkerSlots) {
        Map<String, Long> one = new java.util.HashMap<>();
        Counter counter = new Counter(one, shulkerSlots);
        boolean complete = true;
        for (ItemStack stack : stacks) {
            one.clear();
            try {
                if (!counter.visit(stack, 1L, 0, true)) {
                    complete = false;
                    continue;
                }
                for (var item : one.entrySet())
                    Math.addExact(counts.getOrDefault(item.getKey(), 0L), item.getValue());
                for (var item : one.entrySet())
                    counts.merge(item.getKey(), item.getValue(), Math::addExact);
            } catch (ArithmeticException error) {
                complete = false;
            }
        }
        return complete;
    }

    public static boolean containsNestedItem(ItemStack container, ItemStack target, int shulkerSlots) {
        if (container.isEmpty() || target.isEmpty()
                || (container.get(DataComponents.CONTAINER) == null
                && container.get(DataComponents.BUNDLE_CONTENTS) == null)) return false;
        Map<String, Long> counts = new java.util.HashMap<>();
        if (!collectAll(java.util.List.of(container), counts, shulkerSlots)) return false;
        String id = BuiltInRegistries.ITEM.getKey(target.getItem()).toString();
        long shellCount = container.getItem() == target.getItem() ? container.getCount() : 0;
        return counts.getOrDefault(id, 0L) > shellCount;
    }

    private static boolean hasUnresolvedLoot(ItemStack stack) {
        return stack.get(DataComponents.CONTAINER_LOOT) != null;
    }

    private static final int MAX_DEPTH = 16, MAX_ENTRIES = 4096;

    private static final class Counter {
        private final Map<String, Long> counts;
        private final int shulkerSlots;
        private int remaining = MAX_ENTRIES;

        Counter(Map<String, Long> counts, int shulkerSlots) {
            this.counts = counts;
            this.shulkerSlots = shulkerSlots;
        }

        private boolean visit(ItemStack stack, long multiplier, int depth, boolean outer) {
            if (stack.isEmpty()) return true;
            if (--remaining < 0 || depth > MAX_DEPTH || hasUnresolvedLoot(stack)) return false;

            long amount = Math.multiplyExact(multiplier, stack.getCount());
            String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            counts.merge(itemId, amount, (first, next) -> Math.addExact(first, next));

            if (stack.getItem() instanceof BlockItem blockItem
                    && blockItem.getBlock() instanceof ShulkerBoxBlock) {
                if (!outer) return false;
                ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
                if (contents != null) {
                    NonNullList<ItemStack> slots = NonNullList.withSize(256, ItemStack.EMPTY);
                    contents.copyInto(slots);
                    boolean hasContents = false;
                    for (ItemStack child : slots) hasContents |= !child.isEmpty();
                    if (hasContents && (stack.getCount() != 1 || shulkerSlots != 27 && shulkerSlots != 54)) return false;
                    for (int i = 0; i < slots.size(); i++) {
                        ItemStack child = slots.get(i);
                        if (child.isEmpty()) continue;
                        if (i >= shulkerSlots || !visit(child, amount, depth + 1, false)) return false;
                    }
                }
            }

            if (stack.getItem() instanceof BundleItem) {
                if (stack.getCount() != 1) return false;
                BundleContents contents = stack.get(DataComponents.BUNDLE_CONTENTS);
                if (contents != null && !contents.isEmpty()) {
                    //#if MC>=260102
                    //$$ for (ItemStackTemplate template : contents.items()) {
                    //$$     if (!visit(template.create(), amount, depth + 1, false)) return false;
                    //$$ }
                    //#else
                    for (ItemStack child : contents.items()) {
                        if (!visit(child, amount, depth + 1, false)) return false;
                    }
                    //#endif
                }
            }
            return true;
        }
    }
    //#endif
}
