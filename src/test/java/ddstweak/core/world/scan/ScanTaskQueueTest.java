package ddstweak.core.world.scan;

//#if MC >= 12111
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class ScanTaskQueueTest {
    @Test
    void tasksGetOneSliceEachBeforeAnotherRound() {
        ScanTaskQueue queue = new ScanTaskQueue(() -> 0L);
        Object world = new Object();
        AtomicInteger first = new AtomicInteger();
        AtomicInteger second = new AtomicInteger();

        queue.submit(world, deadline -> first.incrementAndGet() == 2);
        queue.submit(world, deadline -> second.incrementAndGet() == 2);

        queue.tick(world, 100);
        assertEquals(1, first.get());
        assertEquals(1, second.get());
        assertEquals(2, queue.pendingCount());

        queue.tick(world, 100);
        assertEquals(2, first.get());
        assertEquals(2, second.get());
        assertEquals(0, queue.pendingCount());
    }

    @Test
    void sharedBudgetDefersRemainingTasksToNextTick() {
        AtomicLong now = new AtomicLong();
        ScanTaskQueue queue = new ScanTaskQueue(now::get);
        Object world = new Object();
        AtomicInteger first = new AtomicInteger();
        AtomicInteger second = new AtomicInteger();

        queue.submit(world, deadline -> {
            first.incrementAndGet();
            now.set(deadline);
            return true;
        });
        queue.submit(world, deadline -> {
            second.incrementAndGet();
            return true;
        });

        queue.tick(world, 5);
        assertEquals(1, first.get());
        assertEquals(0, second.get());
        queue.tick(world, 5);
        assertEquals(1, second.get());
    }

    @Test
    void worldChangeAndDisconnectCancelQueuedWork() {
        ScanTaskQueue queue = new ScanTaskQueue(() -> 0L);
        AtomicInteger cancelled = new AtomicInteger();
        Object world = new Object();
        ScanTaskQueue.Handle handle = queue.submit(world, new ScanTaskQueue.Task() {
            @Override public boolean runUntil(long deadline) { return false; }
            @Override public void onCancelled() { cancelled.incrementAndGet(); }
        });

        queue.tick(new Object(), 50);
        assertFalse(handle.isActive());
        assertEquals(1, cancelled.get());
        assertEquals(0, queue.pendingCount());

        queue.submit(world, new ScanTaskQueue.Task() {
            @Override public boolean runUntil(long deadline) { return false; }
            @Override public void onCancelled() { cancelled.incrementAndGet(); }
        });
        queue.tick(null, 50);
        assertEquals(2, cancelled.get());
    }

    @Test
    void handlesAndTaskLimitRemainBounded() {
        ScanTaskQueue queue = new ScanTaskQueue(() -> 0L);
        Object world = new Object();
        for (int i = 0; i < ScanTaskQueue.MAX_TASKS; i++) {
            queue.submit(world, deadline -> false);
        }
        assertThrows(IllegalStateException.class, () -> queue.submit(world, deadline -> true));
        assertEquals(ScanTaskQueue.MAX_TASKS, queue.pendingCount());
        queue.clear();
        assertEquals(0, queue.pendingCount());
    }

    @Test
    void failedScanCannotRemainScheduled() {
        ScanTaskQueue queue = new ScanTaskQueue(() -> 0L);
        Object world = new Object();
        AtomicInteger cancelled = new AtomicInteger();
        ScanTaskQueue.Handle handle = queue.submit(world, new ScanTaskQueue.Task() {
            @Override public boolean runUntil(long deadline) { throw new IllegalStateException("scan failed"); }
            @Override public void onCancelled() { cancelled.incrementAndGet(); }
        });
        assertThrows(IllegalStateException.class, () -> queue.tick(world, 100));
        assertFalse(handle.isActive());
        assertEquals(1, cancelled.get());
        assertEquals(0, queue.pendingCount());
    }
}
//#endif
