package ddstweak.integration.dds.fakeplayerdistance;

//#if MC >= 12111
import ddstweak.platform.minecraft.MinecraftCompat;
import net.minecraft.nbt.CompoundTag;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/** Request-correlated, bounded directory pages; publish only complete valid snapshots. */
final class FakePlayerDistanceDirectory {
    private static final int PAGE_SIZE = 32, MAX = 4096;
    private int request, pages, total, next;
    private final List<FakePlayerDistanceClient.Target> entries = new ArrayList<>();
    private final HashSet<UUID> ids = new HashSet<>();

    void reset(int request) {
        this.request = request;
        pages = total = next = 0;
        entries.clear();
        ids.clear();
    }

    int total() { return total; }

    List<FakePlayerDistanceClient.Target> accept(CompoundTag data) {
        int nonce = MinecraftCompat.intOr(data, "request_id", 0);
        int page = MinecraftCompat.intOr(data, "page", -1), expectedPages = MinecraftCompat.intOr(data, "pages", 0);
        int expectedTotal = MinecraftCompat.intOr(data, "total", -1), count = MinecraftCompat.intOr(data, "count", -1);
        int size = Math.min(MAX, expectedTotal);
        if (request == 0 || nonce != request || expectedTotal < 0 || page != next
                || expectedPages != Math.max(1, (size + PAGE_SIZE - 1) / PAGE_SIZE)
                || page >= expectedPages || count != Math.min(PAGE_SIZE, size - page * PAGE_SIZE)
                || (next != 0 && (pages != expectedPages || total != expectedTotal))) return null;
        if (next == 0) { pages = expectedPages; total = expectedTotal; }
        for (int i = 0; i < count; i++) {
            UUID uuid;
            try { uuid = UUID.fromString(MinecraftCompat.stringOr(data, "uuid" + i, "")); }
            catch (IllegalArgumentException ignored) { reset(0); return null; }
            int id = MinecraftCompat.intOr(data, "id" + i, -1);
            String name = MinecraftCompat.stringOr(data, "name" + i, ""), dim = MinecraftCompat.stringOr(data, "dim" + i, "");
            if (id < 0 || name.isEmpty() || name.length() > 256 || dim.isEmpty() || dim.length() > 256 || !ids.add(uuid)) {
                reset(0); return null;
            }
            entries.add(new FakePlayerDistanceClient.Target(uuid, id, name, dim,
                    MinecraftCompat.intOr(data, "x" + i, 0), MinecraftCompat.intOr(data, "y" + i, 0),
                    MinecraftCompat.intOr(data, "z" + i, 0)));
        }
        if (++next != pages) return null;
        return List.copyOf(entries);
    }
}
//#endif
