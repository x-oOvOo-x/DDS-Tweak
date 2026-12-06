package ddstweak.integration.dds.fakeplayerdistance;

//#if MC >= 12111
import ddstweak.integration.dds.fakeplayer.DdsFakePlayerIdentityClient;
import ddstweak.integration.dds.playerinventory.PlayerInventoryTargetType;
import ddstweak.network.DdsClientNetwork;
import ddstweak.platform.minecraft.MinecraftCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Read-only target selection and snapshots, independent of editor sessions.
 * 独立于编辑会话的只读范围选择及同步。 */
final class FakePlayerDistancePreview {
    static final String REQUEST_C2S = "fake_player_distance_preview_c2s";
    static final String STATE_S2C = "fake_player_distance_preview_s2c";
    private static final int MAX_TARGETS = 8;
    private static final long SEND_INTERVAL = 150_000_000L, POLL_INTERVAL = 1_000_000_000L;
    private static final long TIMEOUT = 5_000_000_000L;
    private static final Map<UUID, Entry> selected = new LinkedHashMap<>();
    private static long nextSend;
    private static int nextRequest;

    record Range(Player target, int loading, int simulation) {}
    private static final class Entry {
        final Player target;
        final ClientLevel level;
        final ClientPacketListener connection;
        int request, loading = -1, simulation = -1;
        long sentAt, nextPoll;
        Entry(Minecraft mc, Player target) {
            this.target = target;
            level = mc.level;
            connection = mc.getConnection();
        }
        boolean current(Minecraft mc) {
            return mc.level == level && mc.getConnection() == connection && level != null
                    && level.getEntity(target.getId()) == target
                    && DdsFakePlayerIdentityClient.resolve(target.getUUID()) == PlayerInventoryTargetType.FAKE;
        }
    }

    private FakePlayerDistancePreview() {}

    static void initialize() {
        DdsClientNetwork.registerC2S(REQUEST_C2S);
        DdsClientNetwork.registerS2CHandler(STATE_S2C, FakePlayerDistancePreview::receive);
    }

    static boolean toggleTarget() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || MinecraftCompat.screen(mc) != null) return false;
        if (MinecraftCompat.shiftDown(mc)) {
            boolean hadTargets = !selected.isEmpty();
            clear();
            return hadTargets;
        }
        if (!(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player target)) return false;
        return toggle(mc, target);
    }

    static boolean selected(Player target) { return target != null && selected.containsKey(target.getUUID()); }

    static boolean canToggle(Player target) {
        return target != null && (selected(target) || selected.size() < MAX_TARGETS
                && DdsClientNetwork.canTakeOverInput(REQUEST_C2S)
                && DdsFakePlayerIdentityClient.resolve(target.getUUID()) == PlayerInventoryTargetType.FAKE);
    }

    static boolean toggle(Minecraft mc, Player target) {
        if (target == null) return false;
        if (selected.remove(target.getUUID()) != null) return true;
        if (!DdsClientNetwork.canTakeOverInput(REQUEST_C2S)
                || DdsFakePlayerIdentityClient.resolve(target.getUUID()) != PlayerInventoryTargetType.FAKE
                || selected.size() >= MAX_TARGETS) return false;
        selected.put(target.getUUID(), new Entry(mc, target));
        tick();
        return true;
    }

    static void clear() { selected.clear(); nextSend = 0; }

    static void tick() {
        if (selected.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (!DdsClientNetwork.canTakeOverInput(REQUEST_C2S)) { clear(); return; }
        long now = System.nanoTime();
        selected.values().removeIf(e -> !e.current(mc) || e.request != 0 && now - e.sentAt > TIMEOUT);
        if (now < nextSend) return;
        Entry next = null;
        for (Entry entry : selected.values())
            if (entry.request == 0 && now >= entry.nextPoll && (next == null || entry.nextPoll < next.nextPoll)) next = entry;
        if (next == null) return;
        if (++nextRequest <= 0) nextRequest = 1;
        CompoundTag request = new CompoundTag();
        request.putInt("schema", 1);
        request.putInt("request_id", nextRequest);
        request.putInt("entity_id", next.target.getId());
        request.putString("uuid", next.target.getUUID().toString());
        next.request = nextRequest;
        next.sentAt = now;
        next.nextPoll = now + POLL_INTERVAL;
        nextSend = now + SEND_INTERVAL;
        if (!DdsClientNetwork.send(REQUEST_C2S, request)) clear();
    }

    private static void receive(CompoundTag data) {
        if (MinecraftCompat.intOr(data, "schema", 0) != 1) return;
        UUID id;
        try { id = UUID.fromString(MinecraftCompat.stringOr(data, "uuid", "")); }
        catch (IllegalArgumentException ignored) { return; }
        Entry e = selected.get(id);
        if (e == null || e.request == 0 || e.request != MinecraftCompat.intOr(data, "request_id", 0)
                || e.target.getId() != MinecraftCompat.intOr(data, "entity_id", -1)) return;
        int loading = MinecraftCompat.intOr(data, "loading_preview",
                MinecraftCompat.intOr(data, "loading_effective", -1));
        int simulation = MinecraftCompat.intOr(data, "simulation_effective", -1);
        if (!e.current(Minecraft.getInstance()) || !"ok".equals(MinecraftCompat.stringOr(data, "status", ""))
                || !valid(loading) || !valid(simulation)) { selected.remove(id); return; }
        e.request = 0;
        e.loading = loading;
        e.simulation = simulation;
    }

    /** An editor acknowledgement is authoritative too, and supersedes any older poll. */
    static void acceptEditorState(Player target, int loading, int simulation) {
        Entry e = selected.get(target.getUUID());
        if (e == null || e.target != target || !valid(loading) || !valid(simulation)) return;
        e.loading = loading;
        e.simulation = simulation;
        e.request = 0;
        e.nextPoll = System.nanoTime() + POLL_INTERVAL;
    }

    private static boolean valid(int radius) { return FakePlayerDistanceRange.validRadius(radius); }

    static List<Range> visible() {
        if (selected.isEmpty() || !DdsClientNetwork.canTakeOverInput(REQUEST_C2S)) return List.of();
        Minecraft mc = Minecraft.getInstance();
        List<Range> ranges = new ArrayList<>(selected.size());
        for (Entry e : selected.values())
            if (e.current(mc) && valid(e.loading) && valid(e.simulation)) ranges.add(new Range(e.target, e.loading, e.simulation));
        return ranges;
    }
}
//#endif
