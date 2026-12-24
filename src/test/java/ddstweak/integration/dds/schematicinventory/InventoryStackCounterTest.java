package ddstweak.integration.dds.schematicinventory;

//#if MC>=12111
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
//#if MC>=260102
//$$ import net.minecraft.world.item.ItemStackTemplate;
//#endif
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class InventoryStackCounterTest {
    public static boolean leased(ItemStack stack) {
        return stack.is(Items.SHULKER_BOX);
    }

    public static boolean failedLeaseRead(ItemStack stack) {
        throw new IllegalStateException("unavailable lease");
    }

    @Test void activeOrUnknownLeasePreventsCompletePhysicalRead() throws Exception {
        var lease = InventoryStackCounterTest.class.getMethod("leased", ItemStack.class);
        var failed = InventoryStackCounterTest.class.getMethod("failedLeaseRead", ItemStack.class);
        var stone = new ItemStack(Items.STONE);
        var box = new ItemStack(Items.SHULKER_BOX);
        assertFalse(SchematicInventoryQcaCompat.hasLeasedStack(List.of(ItemStack.EMPTY, stone), lease));
        assertTrue(SchematicInventoryQcaCompat.hasLeasedStack(List.of(stone, box), lease));
        assertTrue(SchematicInventoryQcaCompat.hasLeasedStack(List.of(stone), failed));
        assertTrue(SchematicInventoryQcaCompat.hasLeasedStack(List.of(stone), null));
        assertFalse(SchematicInventoryQcaCompat.hasLeasedStack(List.of(ItemStack.EMPTY), null));
    }

    @Test void countsDirectStacksWithoutMutatingThem() {
        ItemStack stack = new ItemStack(Items.STONE, 64);
        Map<String, Long> counts = new LinkedHashMap<>();
        assertTrue(InventoryStackCounter.collectAll(List.of(stack), counts));
        assertEquals(64L, counts.get("minecraft:stone"));
        assertEquals(64, stack.getCount());
    }

    @Test void countsFilledShulkerShellAndContents() {
        NonNullList<ItemStack> contents = NonNullList.withSize(27, ItemStack.EMPTY);
        contents.set(0, new ItemStack(Items.DIAMOND, 3));
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
        Map<String, Long> counts = new LinkedHashMap<>();
        assertTrue(InventoryStackCounter.collectAll(List.of(box), counts, 27));
        assertEquals(1L, counts.get("minecraft:shulker_box"));
        assertEquals(3L, counts.get("minecraft:diamond"));
    }

    @Test void unreadableShulkerDoesNotEraseOtherConfirmedSlotsOrLeakItsShell() {
        ItemStack invalid = new ItemStack(Items.SHULKER_BOX);
        invalid.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 3))));
        Map<String, Long> counts = new LinkedHashMap<>();
        assertFalse(InventoryStackCounter.collectReadable(List.of(
                new ItemStack(Items.STONE, 64), invalid, new ItemStack(Items.STONE, 32)), counts, 0));
        assertEquals(Map.of("minecraft:stone", 96L), counts);

        counts.clear();
        assertTrue(InventoryStackCounter.collectReadable(List.of(invalid, new ItemStack(Items.STONE, 32)), counts, 27));
        assertEquals(Map.of("minecraft:shulker_box", 1L, "minecraft:diamond", 3L, "minecraft:stone", 32L), counts);
    }

    @Test void countsStackedEmptyShulkersAlongsideOrdinaryMaterials() {
        ItemStack empty = new ItemStack(Items.SHULKER_BOX, 16);
        empty.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(ItemStack.EMPTY)));
        ItemStack plain = new ItemStack(Items.WHITE_SHULKER_BOX, 8);
        ItemStack filled = new ItemStack(Items.SHULKER_BOX);
        filled.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.STONE, 32))));
        Map<String, Long> counts = new LinkedHashMap<>();
        assertTrue(InventoryStackCounter.collectReadable(List.of(empty, plain, filled,
                new ItemStack(Items.STONE, 64)), counts, 27));
        assertEquals(Map.of("minecraft:shulker_box", 17L, "minecraft:white_shulker_box", 8L,
                "minecraft:stone", 96L), counts);
    }

    @Test void countsComponentsAsTheSameNativeItem() {
        ItemStack plain = new ItemStack(Items.STONE, 2);
        ItemStack named = new ItemStack(Items.STONE, 3);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("named stone"));
        Map<String, Long> counts = new LinkedHashMap<>();

        assertTrue(InventoryStackCounter.collectAll(List.of(plain, named), counts, 27));
        assertEquals(5L, counts.get("minecraft:stone"));
    }

    @Test void countsBundleShellAndContents() {
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, bundleContents(List.of(new ItemStack(Items.DIAMOND, 3))));
        Map<String, Long> counts = new LinkedHashMap<>();

        assertTrue(InventoryStackCounter.collectAll(List.of(bundle), counts, 27));
        assertEquals(1L, counts.get("minecraft:bundle"));
        assertEquals(3L, counts.get("minecraft:diamond"));
    }

    @Test void usesTheConfiguredAmsShulkerCapacity() {
        NonNullList<ItemStack> slots = NonNullList.withSize(256, ItemStack.EMPTY);
        slots.set(53, new ItemStack(Items.DIAMOND));
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));

        assertTrue(InventoryStackCounter.collectAll(List.of(box), new LinkedHashMap<>(), 54));
        assertFalse(InventoryStackCounter.collectAll(List.of(box), new LinkedHashMap<>(), 27));
        assertFalse(InventoryStackCounter.collectAll(List.of(box), new LinkedHashMap<>(), 0));
    }

    @Test void rejectsNestedAndAbnormallyStackedContainers() {
        NonNullList<ItemStack> nestedSlots = NonNullList.withSize(256, ItemStack.EMPTY);
        nestedSlots.set(0, new ItemStack(Items.SHULKER_BOX));
        ItemStack nestedBox = new ItemStack(Items.SHULKER_BOX);
        nestedBox.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(nestedSlots));
        assertFalse(InventoryStackCounter.collectAll(List.of(nestedBox), new LinkedHashMap<>(), 27));

        NonNullList<ItemStack> filledSlots = NonNullList.withSize(256, ItemStack.EMPTY);
        filledSlots.set(0, new ItemStack(Items.DIAMOND));
        ItemStack stackedBox = new ItemStack(Items.SHULKER_BOX, 2);
        stackedBox.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(filledSlots));
        assertFalse(InventoryStackCounter.collectAll(List.of(stackedBox), new LinkedHashMap<>(), 27));

        ItemStack stackedBundle = new ItemStack(Items.BUNDLE, 2);
        stackedBundle.set(DataComponents.BUNDLE_CONTENTS, bundleContents(List.of(new ItemStack(Items.DIAMOND))));
        assertFalse(InventoryStackCounter.collectAll(List.of(stackedBundle), new LinkedHashMap<>(), 27));
    }

    @Test void nestedSlotMatchingDoesNotCountTheContainerShell() {
        NonNullList<ItemStack> slots = NonNullList.withSize(256, ItemStack.EMPTY);
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, bundleContents(List.of(new ItemStack(Items.DIAMOND))));
        slots.set(53, bundle);
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));

        assertTrue(InventoryStackCounter.containsNestedItem(box, new ItemStack(Items.DIAMOND), 54));
        assertFalse(InventoryStackCounter.containsNestedItem(box, new ItemStack(Items.DIAMOND), 27));
        assertFalse(InventoryStackCounter.containsNestedItem(box, new ItemStack(Items.SHULKER_BOX), 54));
        assertFalse(InventoryStackCounter.containsNestedItem(new ItemStack(Items.DIAMOND),
                new ItemStack(Items.DIAMOND), 27));
    }

    private static BundleContents bundleContents(List<ItemStack> stacks) {
        //#if MC>=260102
        //$$ return new BundleContents(stacks.stream().map(ItemStackTemplate::fromNonEmptyStack).toList());
        //#else
        return new BundleContents(stacks);
        //#endif
    }
}
//#endif
