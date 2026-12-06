package ddstweak.integration.dds.fakeplayerdistance;

//#if MC >= 12111
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

final class FakePlayerDistanceDirectoryTest {
    @Test void publishesOnlyCompleteMatchingPagesAndRetainsCoordinates() {
        var directory = new FakePlayerDistanceDirectory();
        directory.reset(19);
        assertNull(directory.accept(page(18, 0, 33)));
        assertNull(directory.accept(page(19, 1, 33)));
        assertNull(directory.accept(page(19, 0, 33)));
        var result = directory.accept(page(19, 1, 33));
        assertNotNull(result);
        assertEquals(33, result.size());
        assertEquals(33, directory.total());
        assertEquals("minecraft:the_nether", result.get(32).dimension());
        assertEquals(-32, result.get(32).x());
        assertEquals(64, result.get(32).y());
        assertEquals(32, result.get(32).z());
    }

    @Test void duplicateIdentityAndNewNonceCannotPublishPartialDirectory() {
        var directory = new FakePlayerDistanceDirectory();
        directory.reset(10);
        assertNull(directory.accept(page(10, 0, 33)));
        var duplicate = page(10, 1, 33);
        duplicate.putString("uuid0", new UUID(0, 1).toString());
        assertNull(directory.accept(duplicate));
        directory.reset(11);
        assertNull(directory.accept(page(10, 0, 1)));
        var result = directory.accept(page(11, 0, 1));
        assertNotNull(result);
        assertEquals(1, result.size());
    }

    private static CompoundTag page(int nonce, int page, int total) {
        var data = new CompoundTag();
        int count = Math.min(32, total - page * 32);
        data.putInt("schema", 1);
        data.putInt("request_id", nonce);
        data.putInt("page", page);
        data.putInt("pages", Math.max(1, (total + 31) / 32));
        data.putInt("total", total);
        data.putInt("count", count);
        for (int i = 0; i < count; i++) {
            int n = page * 32 + i;
            data.putString("uuid" + i, new UUID(0, n + 1L).toString());
            data.putInt("id" + i, n + 1);
            data.putString("name" + i, "bot_" + n);
            data.putString("dim" + i, "minecraft:the_nether");
            data.putInt("x" + i, -n);
            data.putInt("y" + i, 64);
            data.putInt("z" + i, n);
        }
        return data;
    }
}
//#endif
