package ddstweak.core.world.scan;

//#if MC >= 12111
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Cooperative, snapshot-style scan of block states in currently loaded client chunks.
 *
 * A task visits a bounded box around the origin. The Section palette is tested before
 * individual blocks; unloaded chunks are skipped rather than requested from a server.
 * Block-state changes during scanning may cause snapshot results to become stale.
 */
public final class LoadedBlockScanTask implements ScanTaskQueue.Task {
    private static final int MAX_HORIZONTAL_RADIUS = 256;
    private static final int MAX_VERTICAL_RADIUS = 128;
    private static final int MAX_MATCHES = 4096;
    private static final int CLOCK_CHECK_INTERVAL = 32;

    private final ClientLevel level;
    private final Predicate<BlockState> predicate;
    private final BiConsumer<BlockPos, BlockState> matchConsumer;
    private final LongSupplier clock;
    private final int maxMatches;
    private final SectionScanCursor sections;
    private final int minX, maxX, minY, maxY, minZ, maxZ;
    private ChunkAccess activeChunk;
    private LevelChunkSection activeSection;
    private int activeChunkX, activeChunkZ, activeSectionY;
    private int x, y, z, lowX, highX, lowY, highY, lowZ, highZ;
    private int visitedSections, matchCount;
    private boolean finished, cancelled;

    public LoadedBlockScanTask(ClientLevel level, BlockPos origin,
                               int horizontalRadius, int verticalRadius, int maxMatches,
                               Predicate<BlockState> predicate,
                               BiConsumer<BlockPos, BlockState> matchConsumer) {
        this(level, origin, horizontalRadius, verticalRadius, maxMatches,
                predicate, matchConsumer, System::nanoTime);
    }

    /** Near-first discovery prevents distant circuit sections starving nearby markers. */
    public static LoadedBlockScanTask nearestFirst(ClientLevel level, BlockPos origin,
                                                    int horizontalRadius, int verticalRadius, int maxMatches,
                                                    Predicate<BlockState> predicate,
                                                    BiConsumer<BlockPos, BlockState> matchConsumer) {
        return new LoadedBlockScanTask(level, origin, horizontalRadius, verticalRadius,
                maxMatches, predicate, matchConsumer, System::nanoTime, true);
    }

    LoadedBlockScanTask(ClientLevel level, BlockPos origin,
                        int horizontalRadius, int verticalRadius, int maxMatches,
                        Predicate<BlockState> predicate,
                        BiConsumer<BlockPos, BlockState> matchConsumer,
                        LongSupplier clock) {
        this(level, origin, horizontalRadius, verticalRadius, maxMatches, predicate, matchConsumer, clock, false);
    }

    private LoadedBlockScanTask(ClientLevel level, BlockPos origin,
                               int horizontalRadius, int verticalRadius, int maxMatches,
                               Predicate<BlockState> predicate,
                               BiConsumer<BlockPos, BlockState> matchConsumer,
                               LongSupplier clock, boolean nearestFirst) {
        this.level = Objects.requireNonNull(level);
        Objects.requireNonNull(origin);
        this.predicate = Objects.requireNonNull(predicate);
        this.matchConsumer = Objects.requireNonNull(matchConsumer);
        this.clock = Objects.requireNonNull(clock);
        this.maxMatches = maxMatches;
        if (horizontalRadius < 0 || horizontalRadius > MAX_HORIZONTAL_RADIUS
                || verticalRadius < 0 || verticalRadius > MAX_VERTICAL_RADIUS
                || maxMatches < 1 || maxMatches > MAX_MATCHES) {
            throw new IllegalArgumentException("Invalid world scan bounds or result limit");
        }
        minX = origin.getX() - horizontalRadius;
        maxX = origin.getX() + horizontalRadius;
        minY = Math.max(origin.getY() - verticalRadius, level.getMinSectionY() << 4);
        maxY = Math.min(origin.getY() + verticalRadius, (level.getMaxSectionY() << 4) - 1);
        minZ = origin.getZ() - horizontalRadius;
        maxZ = origin.getZ() + horizontalRadius;
        sections = nearestFirst
                ? new SectionScanCursor(minX >> 4, maxX >> 4, minY >> 4, maxY >> 4,
                        minZ >> 4, maxZ >> 4, origin.getX() >> 4, origin.getY() >> 4, origin.getZ() >> 4)
                : new SectionScanCursor(minX >> 4, maxX >> 4,
                        minY >> 4, maxY >> 4, minZ >> 4, maxZ >> 4);
    }

    @Override
    public boolean runUntil(long deadlineNanos) {
        if (finished || cancelled) return true;
        // Chunk changes are applied on the client thread: validate on resumption,
        // not once per block, which would turn a scan into thousands of chunk lookups.
        if (activeSection != null &&
                (activeChunk != level.getChunk(activeChunkX, activeChunkZ, ChunkStatus.FULL, false)
                || activeChunk.getSection(activeChunk.getSectionIndexFromSectionY(activeSectionY)) != activeSection)) {
            activeSection = null;
            activeChunk = null;
        }

        while (clock.getAsLong() < deadlineNanos) {
            if (activeSection == null) {
                if (!sections.hasNext()) {
                    finished = true;
                    return true;
                }
                tryLoad(sections.next());
                continue;
            }

            // Limit work between deadline checks without calling nanoTime for every block.
            for (int checked = 0; checked < CLOCK_CHECK_INTERVAL && activeSection != null; checked++) {
                BlockState state = activeSection.getBlockState(x & 15, y & 15, z & 15);
                if (predicate.test(state)) {
                    matchConsumer.accept(new BlockPos(x, y, z), state);
                    if (++matchCount >= maxMatches) {
                        finished = true;
                        activeSection = null;
                        activeChunk = null;
                        return true;
                    }
                }
                stepBlock();
            }
        }
        return false;
    }

    private void tryLoad(SectionScanCursor.Section section) {
        visitedSections++;
        ChunkAccess chunk = level.getChunk(section.x(), section.z(), ChunkStatus.FULL, false);
        if (chunk == null) return;
        int index = chunk.getSectionIndexFromSectionY(section.y());
        if (index < 0 || index >= chunk.getSections().length) return;

        LevelChunkSection candidate = chunk.getSection(index);
        if (!candidate.maybeHas(predicate)) return;

        int sectionX = section.x() << 4;
        int sectionY = section.y() << 4;
        int sectionZ = section.z() << 4;
        lowX = Math.max(minX, sectionX);
        highX = Math.min(maxX, sectionX + 15);
        lowY = Math.max(minY, sectionY);
        highY = Math.min(maxY, sectionY + 15);
        lowZ = Math.max(minZ, sectionZ);
        highZ = Math.min(maxZ, sectionZ + 15);
        x = lowX;
        y = lowY;
        z = lowZ;
        activeChunk = chunk;
        activeSection = candidate;
        activeChunkX = section.x();
        activeChunkZ = section.z();
        activeSectionY = section.y();
    }

    private void stepBlock() {
        if (x < highX) x++;
        else if (z < highZ) {
            x = lowX;
            z++;
        } else if (y < highY) {
            x = lowX;
            z = lowZ;
            y++;
        } else {
            activeSection = null;
            activeChunk = null;
        }
    }

    @Override
    public void onCancelled() {
        cancelled = true;
        activeSection = null;
        activeChunk = null;
    }

    public int visitedSections() {
        return visitedSections;
    }

    public int matchesFound() {
        return matchCount;
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean isCancelled() {
        return cancelled;
    }
}
//#endif
