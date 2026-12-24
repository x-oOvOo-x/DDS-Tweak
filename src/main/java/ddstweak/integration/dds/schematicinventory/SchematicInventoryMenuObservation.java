package ddstweak.integration.dds.schematicinventory;

//#if MC >= 12111
import ddstweak.mixin.integration.schematicinventory.AbstractContainerMenuAccessor;
import ddstweak.mixin.integration.schematicinventory.CompoundContainerAccessor;
import ddstweak.mixin.integration.schematicinventory.SlotContainerAccessor;
import ddstweak.platform.minecraft.MinecraftCompat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Resolve the physical origin of an opened singleplayer menu on the server thread.
 * 客户端的 SimpleContainer 没有坐标；单人模式使用已经打开的真实服务端菜单。
 */
public final class SchematicInventoryMenuObservation {
    private static final long INTERVAL = 250_000_000L;
    private static AbstractContainerMenu menu;
    private static IntegratedServer server;
    private static Object level;
    private static boolean pending;
    private static long nextRead;
    private static Result result;
    private static final SchematicInventoryMenuOpening<Result> OPENING = new SchematicInventoryMenuOpening<>();

    private record Result(String dimension, Map<Integer, BlockPos> slots,
                          Map<BlockPos, Map<String, Long>> counts, long observedAt) {}

    private SchematicInventoryMenuObservation() {}

    static void stop() {
        reset();
        OPENING.clear();
    }

    static void reset() {
        menu = null;
        server = null;
        level = null;
        pending = false;
        nextRead = 0;
        result = null;
    }

    /**
     * Capture the authoritative slot origins before vanilla sends the initial inventory contents.
     * 原版发送初始库存前，在集成服务端读取真实槽位来源；不读取物品数量。
     */
    public static void captureOpening(ServerPlayer player, AbstractContainerMenu opened) {
        if (!(player.level().getServer() instanceof IntegratedServer current)
                || !player.getUUID().equals(MinecraftCompat.gameProfileId(current.getSingleplayerProfile()))) return;
        OPENING.clear();
        if (opened == player.inventoryMenu) return;
        try {
            List<Slot> slots = ((AbstractContainerMenuAccessor) opened).dds$getSlots();
            ServerLevel world = player.level();
            PhysicalMenu physical = physicalMenu(world, slots);
            String dimension = world.dimension().identifier().toString();
            long now = System.nanoTime();
            OPENING.publish(current, player.getUUID(), dimension, opened.containerId, slots.size(),
                    new Result(dimension, physical.positions(), Map.of(), now), now);
        } catch (RuntimeException ignored) {
            // The normal asynchronous observation remains available.
            // 来源无法确认时仍使用原异步读取。
        }
    }

    private static void adoptOpening(Minecraft mc, AbstractContainerMenu opened) {
        IntegratedServer current = mc.getSingleplayerServer();
        if (current == null || mc.player == null || mc.level == null) return;
        trackMenu(mc, current, opened);
        if (result != null) return;
        result = OPENING.take(current, mc.player.getUUID(), mc.level.dimension().identifier().toString(),
                opened.containerId, ((AbstractContainerMenuAccessor) opened).dds$getSlots().size(), System.nanoTime());
    }

    static void tick(Minecraft mc) {
        OPENING.expire(System.nanoTime());
        IntegratedServer current = mc.getSingleplayerServer();
        if (!SchematicInventoryData.validMaterialDemand(mc) || current == null || mc.player == null || mc.level == null
                || mc.player.containerMenu == mc.player.inventoryMenu) {
            reset();
            return;
        }
        AbstractContainerMenu opened = mc.player.containerMenu;
        trackMenu(mc, current, opened);
        adoptOpening(mc, opened);
        long now = System.nanoTime();
        if (pending || nextRead != 0 && now - nextRead < 0) return;
        pending = true;
        nextRead = now + INTERVAL;
        UUID playerId = mc.player.getUUID();
        int menuId = opened.containerId;
        int size = ((AbstractContainerMenuAccessor) opened).dds$getSlots().size();
        Object clientLevel = level;
        try {
            current.execute(() -> {
                Result observed;
                try {
                    observed = read(current, playerId, menuId, size);
                } catch (RuntimeException ignored) {
                    observed = null;
                }
                Result value = observed;
                mc.execute(() -> {
                    if (menu != opened || server != current || level != clientLevel
                            || mc.level != clientLevel || mc.player == null
                            || mc.player.containerMenu != opened) return;
                    pending = false;
                    if (value == null || !value.dimension().equals(mc.level.dimension().identifier().toString())) return;
                    for (var entry : value.counts().entrySet()) {
                        if (result != null && entry.getValue().equals(result.counts().get(entry.getKey()))) continue;
                        BlockPos pos = entry.getKey();
                        SchematicInventoryData.observe(value.dimension(), pos.getX(), pos.getY(), pos.getZ(),
                                entry.getValue(), SchematicInventorySnapshot.Source.INTEGRATED_SERVER, value.observedAt());
                    }
                    result = value;
                });
            });
        } catch (RuntimeException ignored) {
            pending = false;
        }
    }

    private static void trackMenu(Minecraft mc, IntegratedServer current, AbstractContainerMenu opened) {
        if (opened != menu || current != server || mc.level != level) {
            reset();
            menu = opened;
            server = current;
            level = mc.level;
        }
    }

    private static Result read(IntegratedServer server, UUID playerId, int menuId, int size) {
        var player = server.getPlayerList().getPlayer(playerId);
        if (player == null || player.containerMenu == player.inventoryMenu
                || player.containerMenu.containerId != menuId) return null;
        List<Slot> slots = ((AbstractContainerMenuAccessor) player.containerMenu).dds$getSlots();
        if (slots.size() != size) return null;
        var world = player.level();
        PhysicalMenu physical = physicalMenu(world, slots);
        Map<BlockPos, Map<String, Long>> counts = new HashMap<>();
        for (var entry : physical.containers().entrySet()) {
            Container container = entry.getValue();
            if (container instanceof RandomizableContainer randomizable && randomizable.getLootTable() != null)
                continue;
            int capacity = container.getContainerSize();
            if (capacity < 1 || capacity > 54) continue;
            List<ItemStack> stacks = new ArrayList<>(capacity);
            for (int i = 0; i < capacity; i++) stacks.add(container.getItem(i));
            if (SchematicInventoryQcaCompat.hasLeasedStack(stacks)) continue;
            Map<String, Long> items = new HashMap<>();
            if (InventoryStackCounter.collectAll(stacks, items)) counts.put(entry.getKey(), Map.copyOf(items));
        }
        return new Result(world.dimension().identifier().toString(), physical.positions(),
                Map.copyOf(counts), System.nanoTime());
    }

    private record PhysicalMenu(Map<Integer, BlockPos> positions, Map<BlockPos, Container> containers) {}

    private static PhysicalMenu physicalMenu(ServerLevel world, List<Slot> slots) {
        Map<Integer, BlockPos> positions = new HashMap<>();
        Map<BlockPos, Container> containers = new HashMap<>();
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            Container source = ((SlotContainerAccessor) (Object) slot).dds$getContainer();
            if (source instanceof CompoundContainer compound) {
                CompoundContainerAccessor accessor = (CompoundContainerAccessor) compound;
                Container first = accessor.dds$getFirst();
                source = slot.getContainerSlot() < first.getContainerSize() ? first : accessor.dds$getSecond();
            }
            if (!(source instanceof BlockEntity entity) || !SchematicInventoryStorage.isStorageContainer(entity))
                continue;
            BlockPos pos = entity.getBlockPos();
            var chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null || world.getBlockEntity(pos) != entity) continue;
            positions.put(i, pos);
            containers.put(pos, source);
        }
        return new PhysicalMenu(Map.copyOf(positions), containers);
    }

    static boolean isBoundSlot(Minecraft mc, Slot slot, InventoryQueryWire.Request scope) {
        if (mc.getSingleplayerServer() == null || mc.player == null
                || mc.player.containerMenu == mc.player.inventoryMenu
                || ((SlotContainerAccessor) (Object) slot).dds$getContainer() instanceof Inventory) return false;
        adoptOpening(mc, mc.player.containerMenu);
        // While provenance is pending, do not paint a potentially bound storage slot.
        if (menu != mc.player.containerMenu || server != mc.getSingleplayerServer()
                || level != mc.level || result == null) return true;
        int index = ((AbstractContainerMenuAccessor) menu).dds$getSlots().indexOf(slot);
        BlockPos pos = result.slots().get(index);
        return pos != null && scope.contains(result.dimension(), pos.getX(), pos.getY(), pos.getZ());
    }
}
//#else
//$$ final class SchematicInventoryMenuObservation {}
//#endif
