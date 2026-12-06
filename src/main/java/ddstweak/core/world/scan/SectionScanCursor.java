package ddstweak.core.world.scan;

//#if MC >= 12111
import java.util.NoSuchElementException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Deterministic traversal of inclusive chunk-section coordinates.
 * Default traversal is lazy; the optional nearest-first mode prepares
 * only the bounded section-coordinate list, never chunk contents.
 */
public final class SectionScanCursor {
    private final int minX, maxX, minY, maxY, minZ, maxZ;
    private int x, y, z;
    private boolean remaining;
    private List<Section> nearFirst;
    private int nearIndex;

    public SectionScanCursor(int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        this.minX = minX;
        this.maxX = maxX;
        this.minY = minY;
        this.maxY = maxY;
        this.minZ = minZ;
        this.maxZ = maxZ;
        this.x = minX;
        this.y = minY;
        this.z = minZ;
        this.remaining = minX <= maxX && minY <= maxY && minZ <= maxZ;
    }

    /** Near-first order for redstone inspection; the original lazy order remains unchanged. */
    public SectionScanCursor(int minX, int maxX, int minY, int maxY, int minZ, int maxZ,
                             int originX, int originY, int originZ) {
        this(minX, maxX, minY, maxY, minZ, maxZ);
        nearFirst = new ArrayList<>();
        for (int sx = minX; sx <= maxX; sx++)
            for (int sy = minY; sy <= maxY; sy++)
                for (int sz = minZ; sz <= maxZ; sz++)
                    nearFirst.add(new Section(sx, sy, sz));
        nearFirst.sort(Comparator.comparingLong((Section s) -> distanceSquared(s, originX, originY, originZ))
                .thenComparingInt(Section::x).thenComparingInt(Section::y).thenComparingInt(Section::z));
    }

    private static long distanceSquared(Section s, int x, int y, int z) {
        long dx = (long) s.x() - x, dy = (long) s.y() - y, dz = (long) s.z() - z;
        return dx * dx + dy * dy + dz * dz;
    }

    public boolean hasNext() {
        return nearFirst == null ? remaining : nearIndex < nearFirst.size();
    }

    public Section next() {
        if (!hasNext()) throw new NoSuchElementException("No more chunk sections");
        if (nearFirst != null) return nearFirst.get(nearIndex++);
        Section result = new Section(x, y, z);
        if (y < maxY) y++;
        else if (z < maxZ) {
            y = minY;
            z++;
        } else if (x < maxX) {
            y = minY;
            z = minZ;
            x++;
        } else {
            remaining = false;
        }
        return result;
    }

    public record Section(int x, int y, int z) {}
}
//#endif
