//#if MC >= 12111
package ddstweak.feature.redstoneinspector;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RedstoneOverlayRefreshQueueTest {
    @Test
    void returnsBoundedBatchesInRoundRobinOrderWithoutDuplicates() {
        RedstoneOverlayRefreshQueue queue = new RedstoneOverlayRefreshQueue();
        BlockPos first = new BlockPos(1, 2, 3);
        BlockPos second = new BlockPos(4, 5, 6);
        BlockPos third = new BlockPos(7, 8, 9);

        queue.add(first);
        queue.add(first);
        queue.add(second);
        queue.add(third);

        assertEquals(List.of(first, second), queue.nextBatch(2));
        assertEquals(List.of(third, first), queue.nextBatch(2));
        assertEquals(List.of(second, third, first), queue.nextBatch(10));
        assertEquals(3, queue.size());
    }

    @Test
    void allocationFreeCursorPreservesFairnessAcrossRemovals() {
        RedstoneOverlayRefreshQueue queue = new RedstoneOverlayRefreshQueue();
        BlockPos a = new BlockPos(1, 2, 3);
        BlockPos b = new BlockPos(4, 5, 6);
        BlockPos c = new BlockPos(7, 8, 9);
        assertNull(queue.next());
        queue.add(a);
        queue.add(b);
        queue.add(c);
        assertEquals(a, queue.next());
        queue.remove(b);
        assertEquals(c, queue.next());
        assertEquals(a, queue.next());
        queue.clear();
        assertNull(queue.next());
    }

    @Test
    void removeAndClearReleaseQueuedPositions() {
        RedstoneOverlayRefreshQueue queue = new RedstoneOverlayRefreshQueue();
        BlockPos first = new BlockPos(1, 2, 3);
        BlockPos second = new BlockPos(4, 5, 6);
        queue.add(first);
        queue.add(second);

        queue.remove(first);
        assertEquals(List.of(second), queue.nextBatch(64));
        queue.clear();

        assertEquals(0, queue.size());
        assertTrue(queue.nextBatch(64).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> queue.nextBatch(-1));
    }
}
//#endif
