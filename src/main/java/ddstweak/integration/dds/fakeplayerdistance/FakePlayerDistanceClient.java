package ddstweak.integration.dds.fakeplayerdistance;

//#if MC >= 12111
import ddstweak.core.world.overlay.WorldOverlayManager;
import ddstweak.integration.dds.fakeplayer.DdsFakePlayerIdentityClient;
import ddstweak.integration.dds.playerinventory.PlayerInventoryTargetType;
import ddstweak.network.DdsClientNetwork;
import ddstweak.network.DdsClientSessionHooks;
import ddstweak.platform.minecraft.MinecraftCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.UUID;

/** Connection- and entity-instance-bound editor state. Server snapshots remain authoritative. */
public final class FakePlayerDistanceClient {
    public static final String REQUEST_C2S = "fake_player_distance_request_c2s";
    public static final String STATE_S2C = "fake_player_distance_state_s2c";
    public static final String DIRECTORY_S2C = "fake_player_distance_directory_s2c";
    public static final int SCHEMA = 1, INHERIT = -1;
    private static final long SEND_INTERVAL = 100_000_000L, POLL_INTERVAL = 1_000_000_000L;
    private static final long TIMEOUT = 5_000_000_000L;
    private static int nextRequest;
    private static Session active;
    private static boolean initialized;
    private FakePlayerDistanceClient() {}

    public record State(int loading, int loadingEffective, int loadingServer,
                        int simulation, int simulationEffective, int simulationServer, int min, int max) {}
    private record Edit(String action, int value) {}

    record Target(UUID uuid, int entityId, String name, String dimension, int x, int y, int z) {
        static Target local(Minecraft mc, Player player) {
            var pos = player.blockPosition();
            return new Target(player.getUUID(), player.getId(), player.getName().getString(),
                    mc.level.dimension().identifier().toString(), pos.getX(), pos.getY(), pos.getZ());
        }
        Player tracked(Minecraft mc) {
            if (mc.level == null || !dimension.equals(mc.level.dimension().identifier().toString())) return null;
            return mc.level.getEntity(entityId) instanceof Player player && uuid.equals(player.getUUID())
                    && DdsFakePlayerIdentityClient.resolve(uuid) == PlayerInventoryTargetType.FAKE ? player : null;
        }
        boolean same(Target other) { return uuid.equals(other.uuid) && entityId == other.entityId; }
    }

    static final class Session {
        final ClientLevel level;
        final ClientPacketListener connection;
        Target target;
        final Player initialEntity;
        final String uuid;
        final int entityId;
        final Map<String, Integer> queued = new LinkedHashMap<>();
        FakePlayerDistanceScreen screen;
        String token = "", status = "waiting";
        State state;
        Edit inFlight;
        int pending;
        long sentAt, nextSend, nextPoll;
        boolean closing;
        Target switchTo;
        List<Target> directory = List.of();
        int directoryTotal;
        final FakePlayerDistanceDirectory directoryBuffer = new FakePlayerDistanceDirectory();
        Session(Minecraft mc, Target target, Player initialEntity) {
            level = mc.level;
            connection = mc.getConnection();
            this.target = target;
            this.initialEntity = initialEntity;
            uuid = target.uuid().toString();
            entityId = target.entityId();
        }
        int configured(String field) {
            int v = state == null ? INHERIT : field.equals("loading") ? state.loading : state.simulation;
            if (inFlight != null && inFlight.action.equals("reset")) v = INHERIT;
            if (inFlight != null && inFlight.action.equals(field)) v = inFlight.value;
            for (var e : queued.entrySet()) {
                if (e.getKey().equals("reset")) v = INHERIT;
                else if (e.getKey().equals(field)) v = e.getValue();
            }
            return v;
        }
        int projected(String field) {
            int cap = field.equals("loading") ? state.loadingServer : state.simulationServer;
            int value = configured(field);
            return value == INHERIT ? cap : Math.min(value, cap);
        }
        boolean ready() { return state != null && !token.isEmpty() && !closing && switchTo == null; }
        boolean hasPendingEdits() {
            return !queued.isEmpty() || inFlight != null && !"poll".equals(inFlight.action) && !"open".equals(inFlight.action);
        }
    }

    public static void initialize() {
        if (initialized) return;
        DdsClientNetwork.registerC2S(REQUEST_C2S);
        DdsClientNetwork.registerS2CHandler(STATE_S2C, FakePlayerDistanceClient::receive);
        DdsClientNetwork.registerS2CHandler(DIRECTORY_S2C, FakePlayerDistanceClient::receiveDirectory);
        DdsClientSessionHooks.registerResetHook(FakePlayerDistanceClient::reset);
        FakePlayerDistancePreview.initialize();
        WorldOverlayManager.registerLayer("ddstweak:fake_player_distance", 180, FakePlayerDistanceOverlay::render);
        initialized = true;
    }

    public static boolean togglePreview() { return FakePlayerDistancePreview.toggleTarget(); }

    public static boolean openTarget() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || MinecraftCompat.screen(mc) != null || active != null
                || !DdsClientNetwork.canTakeOverInput(REQUEST_C2S)
                || !(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player target)
                || DdsFakePlayerIdentityClient.resolve(target.getUUID()) != PlayerInventoryTargetType.FAKE) return false;
        Session session = new Session(mc, Target.local(mc, target), target);
        active = session;
        if (!send(session, new Edit("open", 0))) { active = null; return false; }
        session.screen = new FakePlayerDistanceScreen(session);
        MinecraftCompat.setScreen(mc, session.screen);
        return true;
    }

    static List<Target> targets(Session s) {
        return s.directory.isEmpty() ? List.of(s.target) : s.directory;
    }

    static void switchTarget(Session s, Target target) {
        if (active != s || !s.ready() || s.target.same(target)
                || s.directory.stream().noneMatch(target::same)) return;
        s.switchTo = target;
        pump(s);
    }

    private static void beginSwitch(Session old) {
        Minecraft mc = Minecraft.getInstance();
        Target target = old.switchTo;
        if (old.directory.stream().noneMatch(target::same)) { old.switchTo = null; return; }
        Session next = new Session(mc, target, null);
        next.directory = old.directory;
        next.directoryTotal = old.directoryTotal;
        next.screen = old.screen;
        active = next;
        next.screen.replaceSession(next);
        if (!send(next, new Edit("open", 0))) invalidate(next);
    }

    private static void receiveDirectory(CompoundTag data) {
        Session s = active;
        if (s == null || s.pending == 0 || MinecraftCompat.intOr(data, "request_id", 0) != s.pending
                || MinecraftCompat.intOr(data, "schema", 0) != SCHEMA) return;
        List<Target> complete = s.directoryBuffer.accept(data);
        if (complete == null) return;
        String currentDimension = s.level.dimension().identifier().toString();
        s.directory = complete.stream().sorted(java.util.Comparator
                .comparing((Target t) -> !currentDimension.equals(t.dimension()))
                .thenComparing(Target::dimension).thenComparing(Target::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Target::uuid)).toList();
        s.directoryTotal = s.directoryBuffer.total();
        for (Target t : complete) if (s.target.same(t)) { s.target = t; break; }
    }

    static void change(Session session, String field, int value) {
        if (active != session || !session.ready()) return;
        if ("reset".equals(field)) {
            session.queued.clear();
            session.queued.put(field, INHERIT);
        } else {
            if (value != INHERIT && (value < session.state.min || value > session.state.max)) return;
            if (session.configured(field) == value) return;
            session.queued.remove(field);
            session.queued.put(field, value);
        }
        pump(session);
    }

    static void close(Session session) {
        if (active != session) return;
        session.closing = true;
        session.switchTo = null;
        if (session.token.isEmpty()) { active = null; return; }
        pump(session);
    }

    public static void onClientTick() {
        FakePlayerDistancePreview.tick();
        Session s = active;
        if (s == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (!targetCurrent(mc, s) || !DdsClientNetwork.canSend(REQUEST_C2S)
                || (s.pending != 0 && System.nanoTime() - s.sentAt > TIMEOUT)) {
            invalidate(s);
            return;
        }
        pump(s);
    }

    private static boolean targetCurrent(Minecraft mc, Session s) {
        if (mc.getConnection() != s.connection || mc.level != s.level || mc.level == null
                || DdsFakePlayerIdentityClient.resolve(s.target.uuid()) != PlayerInventoryTargetType.FAKE) return false;
        // The initial aim is locally verified. Remote choices use the server's UUID/entity ID/token.
        if (s.initialEntity != null && mc.level.getEntity(s.entityId) != s.initialEntity)
            return s.directory.stream().anyMatch(s.target::same);
        return true;
    }

    private static void pump(Session s) {
        if (active != s || s.pending != 0 || s.token.isEmpty()) return;
        long now = System.nanoTime();
        if (now < s.nextSend) return;
        if (!s.queued.isEmpty()) {
            var first = s.queued.entrySet().iterator().next();
            Edit edit = new Edit(first.getKey(), first.getValue());
            s.queued.remove(edit.action);
            if (!send(s, edit)) invalidate(s);
        } else if (s.closing) {
            send(s, new Edit("close", 0));
            active = null;
        } else if (s.switchTo != null) {
            beginSwitch(s);
        } else if (now >= s.nextPoll && !send(s, new Edit("poll", 0))) {
            invalidate(s);
        }
    }

    private static boolean send(Session s, Edit edit) {
        if (++nextRequest <= 0) nextRequest = 1;
        CompoundTag data = new CompoundTag();
        data.putInt("schema", SCHEMA);
        data.putInt("request_id", nextRequest);
        data.putString("action", edit.action);
        data.putString("uuid", s.uuid);
        data.putInt("entity_id", s.entityId);
        if (!"open".equals(edit.action)) data.putString("session", s.token);
        if ("loading".equals(edit.action) || "simulation".equals(edit.action)) data.putInt("value", edit.value);
        s.directoryBuffer.reset(nextRequest);
        s.pending = nextRequest;
        s.inFlight = edit;
        s.sentAt = System.nanoTime();
        s.nextSend = s.sentAt + SEND_INTERVAL;
        s.nextPoll = s.sentAt + POLL_INTERVAL;
        return DdsClientNetwork.send(REQUEST_C2S, data);
    }

    private static void receive(CompoundTag data) {
        Session s = active;
        if (s == null || s.pending == 0 || MinecraftCompat.intOr(data, "schema", 0) != SCHEMA
                || MinecraftCompat.intOr(data, "request_id", 0) != s.pending
                || MinecraftCompat.intOr(data, "entity_id", -1) != s.entityId
                || !s.uuid.equals(MinecraftCompat.stringOr(data, "uuid", ""))) return;
        String token = MinecraftCompat.stringOr(data, "session", "");
        String status = MinecraftCompat.stringOr(data, "status", "");
        Edit sent = s.inFlight;
        s.pending = 0;
        s.inFlight = null;
        if (sent == null || (!"open".equals(sent.action) && !s.token.equals(token))) {
            invalidate(s); return;
        }
        if ("native_unverified".equals(status)) { s.status = status; return; }
        if (!"ok".equals(status) && !"rate_limited".equals(status) && !"bad_value".equals(status)) {
            invalidate(s); return;
        }
        if (token.length() != 36 || MinecraftCompat.intOr(data, "editable", 0) != 1) {
            invalidate(s); return;
        }
        State received = parseState(data);
        if (received == null) { invalidate(s); return; }
        s.token = token;
        s.state = received;
        Player tracked = s.target.tracked(Minecraft.getInstance());
        if (tracked != null) FakePlayerDistancePreview.acceptEditorState(tracked,
                MinecraftCompat.intOr(data, "loading_preview", received.loadingEffective()), received.simulationEffective());
        s.status = "";
        // Keep newer edits; retry a rate-limited field only when not superseded.
        if ("rate_limited".equals(status) && !s.queued.containsKey("reset")
                && !s.queued.containsKey(sent.action)) {
            if ("reset".equals(sent.action)) {
                var newer = new LinkedHashMap<>(s.queued);
                s.queued.clear();
                s.queued.put("reset", INHERIT);
                s.queued.putAll(newer);
            } else s.queued.put(sent.action, sent.value);
        }
        pump(s);
    }

    private static State parseState(CompoundTag data) {
        int min = MinecraftCompat.intOr(data, "min", 0), max = MinecraftCompat.intOr(data, "max", 0);
        int lc = MinecraftCompat.intOr(data, "loading_configured", -2);
        int le = MinecraftCompat.intOr(data, "loading_effective", -1);
        int ls = MinecraftCompat.intOr(data, "loading_server", -1);
        int sc = MinecraftCompat.intOr(data, "simulation_configured", -2);
        int se = MinecraftCompat.intOr(data, "simulation_effective", -1);
        int ss = MinecraftCompat.intOr(data, "simulation_server", -1);
        if (min < 0 || min > 2 || max != 32 || !valid(lc, min, max) || !valid(sc, min, max)
                || ls < 0 || ss < 0 || le != (lc == INHERIT ? ls : Math.min(lc, ls))
                || se != (sc == INHERIT ? ss : Math.min(sc, ss))) return null;
        return new State(lc, le, ls, sc, se, ss, min, max);
    }

    private static boolean valid(int v, int min, int max) { return v == INHERIT || v >= min && v <= max; }
    private static void reset() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isSameThread()) {
            FakePlayerDistancePreview.clear();
            if (active != null) invalidate(active);
        } else mc.execute(() -> {
            if (!DdsClientNetwork.isServerProtocolActive()) {
                FakePlayerDistancePreview.clear();
                if (active != null) invalidate(active);
            }
        });
    }
    private static void invalidate(Session s) {
        if (active != s) return;
        active = null;
        Minecraft mc = Minecraft.getInstance();
        if (s.screen != null && MinecraftCompat.screen(mc) == s.screen) MinecraftCompat.setScreen(mc, null);
    }
}
//#endif
