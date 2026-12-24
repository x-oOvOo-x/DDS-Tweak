package ddstweak.integration.dds.schematicinventory;

import java.util.List;
import java.util.TreeSet;

/**
 * Finds a free button rectangle without moving existing menu elements.
 * 根据实际占位寻找按钮空间，不移动现有菜单元素。
 */
public final class SchematicInventoryMenuLayout {
    private static final int GAP = 2, MARGIN = 12, TOP = 30, HEIGHT = 20, FOOTER = 26;

    private SchematicInventoryMenuLayout() {}

    public record Rect(int x, int y, int width, int height) {
        boolean overlaps(Rect other) {
            return x < other.x + other.width + GAP && x + width + GAP > other.x
                    && y < other.y + other.height + GAP && y + height + GAP > other.y;
        }
    }

    public static Rect find(int screenWidth, int screenHeight, int minWidth, List<Rect> occupied) {
        int bottom = screenHeight - FOOTER;
        if (screenWidth < 2 * MARGIN + minWidth || bottom < TOP + HEIGHT) return null;
        Rect first = occupied.stream().filter(r -> r.x == MARGIN && r.y == TOP)
                .findFirst().orElse(null);
        int width = Math.max(minWidth, first == null ? minWidth : first.width);
        width = Math.min(width, screenWidth - 2 * MARGIN);
        int preferredY = TOP;
        TreeSet<Integer> columns = new TreeSet<>(), rows = new TreeSet<>();
        columns.add(MARGIN);
        rows.add(TOP);
        for (Rect r : occupied) {
            if (r.y >= bottom) continue;
            if (r.x == MARGIN && r.y >= TOP) preferredY = Math.max(preferredY, r.y + r.height + GAP);
            if (r.x >= MARGIN) columns.add(r.x);
            if (r.x + r.width + GAP >= MARGIN) columns.add(r.x + r.width + GAP);
            if (r.y + r.height + GAP >= TOP) rows.add(r.y + r.height + GAP);
        }
        Rect preferred = new Rect(MARGIN, preferredY, width, HEIGHT);
        if (fits(preferred, screenWidth, bottom, occupied)) return preferred;
        // Preserve the original row height and minimum label width in narrow menus.
        // 紧凑界面优先寻找其他空位，保持原生按钮高度与文字宽度。
        for (int w : new int[]{width, minWidth}) {
            for (int y : rows) {
                for (int x : columns) {
                    Rect candidate = new Rect(x, y, w, HEIGHT);
                    if (fits(candidate, screenWidth, bottom, occupied)) return candidate;
                }
            }
        }
        return null;
    }

    private static boolean fits(Rect r, int screenWidth, int bottom, List<Rect> occupied) {
        return r.x >= MARGIN && r.y >= TOP && r.x + r.width <= screenWidth - MARGIN
                && r.y + r.height + GAP <= bottom
                && occupied.stream().noneMatch(r::overlaps);
    }
}
