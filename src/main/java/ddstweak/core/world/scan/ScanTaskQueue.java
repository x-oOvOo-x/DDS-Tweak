package ddstweak.core.world.scan;

//#if MC >= 12111
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Bounded, client-thread-only, cooperative scan task queue.
 * Tasks must stop their own work at the supplied monotonic deadline.
 */
public final class ScanTaskQueue {
    public static final int MAX_TASKS = 32;
    private final Deque<Handle> pending = new ArrayDeque<>();
    private final LongSupplier clock;
    private Object session;

    public interface Task {
        /** Return true when this scan is complete. */
        boolean runUntil(long deadlineNanos);

        default void onCancelled() {}
    }

    public ScanTaskQueue() {
        this(System::nanoTime);
    }

    ScanTaskQueue(LongSupplier clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    public Handle submit(Object world, Task task) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(task, "task");
        enterSession(world);
        if (pending.size() >= MAX_TASKS) {
            throw new IllegalStateException("World scan task limit reached");
        }
        Handle handle = new Handle(task);
        pending.addLast(handle);
        return handle;
    }

    /**
     * Runs at most one cooperative slice per pending task, in round-robin order.
     * The deadline is shared by all tasks; individual tasks must honor it.
     */
    public void tick(Object world, long budgetNanos) {
        enterSession(world);
        if (world == null || budgetNanos <= 0) return;

        long deadline = clock.getAsLong() + budgetNanos;
        int slices = pending.size();
        while (slices-- > 0 && !pending.isEmpty() && clock.getAsLong() < deadline) {
            Handle handle = pending.removeFirst();
            if (!handle.active) continue;
            try {
                boolean complete = handle.task.runUntil(deadline);
                if (handle.active) {
                    if (complete) handle.active = false;
                    else pending.addLast(handle);
                }
            } catch (RuntimeException error) {
                try {
                    handle.cancel();
                } catch (RuntimeException cancellationError) {
                    error.addSuppressed(cancellationError);
                }
                throw error;
            }
        }
    }

    /** Session identity is compared by reference, not by equals(). */
    public void enterSession(Object world) {
        if (session == world) return;
        clear();
        session = world;
    }

    public void clear() {
        while (!pending.isEmpty()) {
            pending.removeFirst().cancel();
        }
    }

    public int pendingCount() {
        return pending.size();
    }

    public final class Handle {
        private final Task task;
        private boolean active = true;

        private Handle(Task task) {
            this.task = task;
        }

        public boolean isActive() {
            return active;
        }

        public boolean cancel() {
            if (!active) return false;
            active = false;
            pending.remove(this);
            task.onCancelled();
            return true;
        }
    }
}
//#endif
