package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialArea;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Bounded v2 material query contract; counts follow the requested item order.
 * 有界 v2 材料库存查询，返回数量严格按请求物品顺序对应。
 */
public final class InventoryQueryWire {
    public static final int SCHEMA = 2, MAX_ITEMS = 128, MAX_ITEM_TEXT = 8192;
    private static final int MAX_REGIONS = 32, MAX_REGION_TEXT = 8192;
    private static final int MAX_LOCATIONS = 256, MAX_LOCATION_TEXT = 24000;

    private InventoryQueryWire() {}

    public static final class Request {
        public final String regions, scope, items;
        public final List<String> targets;
        public final boolean locate;
        public final boolean nearby;
        public final String nearbyDimension;
        private final int centerChunkX, centerSectionY, centerChunkZ;
        private final List<MaterialArea> selectedAreas;
        private final String stockScope;

        private Request(String regions, String scope, String items, List<String> targets,
                        boolean locate, List<MaterialArea> selectedAreas, boolean nearby,
                        String nearbyDimension, int centerChunkX, int centerSectionY, int centerChunkZ) {
            this.regions = regions;
            this.scope = scope;
            this.items = items;
            this.targets = Collections.unmodifiableList(new ArrayList<>(targets));
            this.locate = locate;
            this.nearby = nearby;
            this.nearbyDimension = nearbyDimension;
            this.centerChunkX = centerChunkX;
            this.centerSectionY = centerSectionY;
            this.centerChunkZ = centerChunkZ;
            this.selectedAreas = Collections.unmodifiableList(new ArrayList<>(selectedAreas));
            List<String> geometry = new ArrayList<>(selectedAreas.size());
            for (MaterialArea area : selectedAreas)
                geometry.add(area.id + "," + area.dimension + "," + area.minX + "," + area.minY + "," + area.minZ
                        + "," + area.maxX + "," + area.maxY + "," + area.maxZ);
            Collections.sort(geometry);
            this.stockScope = String.join(";", geometry);
        }

        public List<MaterialArea> selectedAreas() { return selectedAreas; }

        String stockScope() { return stockScope; }

        public boolean contains(String dimension, int x, int y, int z) {
            if (nearby) {
                double dx = x + 0.5 - (centerChunkX * 16.0 + 8.0);
                double dy = y + 0.5 - (centerSectionY * 16.0 + 8.0);
                double dz = z + 0.5 - (centerChunkZ * 16.0 + 8.0);
                return nearbyDimension.equals(dimension)
                        && x >= -30000000 && x <= 30000000
                        && y >= -2048 && y <= 2047
                        && z >= -30000000 && z <= 30000000
                        && dx * dx + dy * dy + dz * dz <= 96.0 * 96.0;
            }
            for (MaterialArea area : selectedAreas) {
                if (area.dimension.equals(dimension) && x >= area.minX && x <= area.maxX
                        && y >= area.minY && y <= area.maxY && z >= area.minZ && z <= area.maxZ)
                    return true;
            }
            return false;
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Request)) return false;
            Request request = (Request) other;
            return locate == request.locate && nearby == request.nearby
                    && centerChunkX == request.centerChunkX && centerSectionY == request.centerSectionY
                    && centerChunkZ == request.centerChunkZ && Objects.equals(nearbyDimension, request.nearbyDimension)
                    && regions.equals(request.regions) && scope.equals(request.scope) && items.equals(request.items);
        }

        @Override public int hashCode() {
            return Objects.hash(regions, scope, items, locate, nearby, nearbyDimension,
                    centerChunkX, centerSectionY, centerChunkZ);
        }
    }

    /**
     * Partition the complete material list without truncating distinct item IDs.
     * 按协议条数和文本长度分批查询，不截断原生材料列表。
     */
    public static List<Request> encodeBatches(List<MaterialArea> catalog, List<String> selected, List<String> items) {
        return encodeBatches(catalog, selected, items, false);
    }

    /** Split a complete location target set without truncating material IDs. */
    public static List<Request> encodeBatches(List<MaterialArea> catalog, List<String> selected,
                                              List<String> items, boolean locate) {
        Objects.requireNonNull(items);
        List<Request> result = new ArrayList<>();
        List<String> batch = new ArrayList<>();
        int length = 0;
        for (String id : new LinkedHashSet<>(items)) {
            if (id == null || id.length() > 128 || !id.matches("[a-z0-9._-]+:[a-z0-9/._-]+"))
                throw new IllegalArgumentException("Invalid item identifier");
            int added = id.length() + (batch.isEmpty() ? 0 : 1);
            if (batch.size() == MAX_ITEMS || length + added > MAX_ITEM_TEXT) {
                result.add(encode(catalog, selected, batch, locate));
                batch = new ArrayList<>();
                length = 0;
                added = id.length();
            }
            batch.add(id);
            length += added;
        }
        if (!batch.isEmpty()) result.add(encode(catalog, selected, batch, locate));
        return Collections.unmodifiableList(result);
    }

    /**
     * Encode location-only batches for the server-derived 64-block player vicinity.
     * No material-area geometry is sent or used as a search boundary.
     */
    public static List<Request> encodeNearbyBatches(String dimension, int centerChunkX,
                                                     int centerSectionY, int centerChunkZ,
                                                     List<String> items) {
        if (dimension == null || !dimension.matches("[a-z0-9._-]+:[a-z0-9/._-]+")
                || centerChunkX < -1_875_000 || centerChunkX > 1_875_000
                || centerChunkZ < -1_875_000 || centerChunkZ > 1_875_000
                || centerSectionY < -128 || centerSectionY > 127 || items == null)
            throw new IllegalArgumentException("Invalid nearby query");
        List<Request> result = new ArrayList<>();
        List<String> batch = new ArrayList<>();
        int length = 0;
        for (String id : new LinkedHashSet<>(items)) {
            if (id == null || id.length() > 128 || !id.matches("[a-z0-9._-]+:[a-z0-9/._-]+"))
                throw new IllegalArgumentException("Invalid item identifier");
            int added = id.length() + (batch.isEmpty() ? 0 : 1);
            if (batch.size() == MAX_ITEMS || length + added > MAX_ITEM_TEXT) {
                result.add(nearbyRequest(dimension, centerChunkX, centerSectionY, centerChunkZ, batch));
                batch = new ArrayList<>();
                length = 0;
                added = id.length();
            }
            batch.add(id);
            length += added;
        }
        if (!batch.isEmpty())
            result.add(nearbyRequest(dimension, centerChunkX, centerSectionY, centerChunkZ, batch));
        return Collections.unmodifiableList(result);
    }

    private static Request nearbyRequest(String dimension, int centerChunkX,
                                         int centerSectionY, int centerChunkZ, List<String> items) {
        String itemText = String.join(",", items);
        return new Request("", "", itemText, items, true, Collections.emptyList(),
                true, dimension, centerChunkX, centerSectionY, centerChunkZ);
    }

    public static Request encode(List<MaterialArea> catalog, List<String> selected, List<String> items) {
        return encode(catalog, selected, items, false);
    }

    public static Request encode(List<MaterialArea> catalog, List<String> selected, List<String> items, boolean locate) {
        if (catalog == null || selected == null || items == null
                || selected.isEmpty() || selected.size() > MAX_REGIONS
                || items.isEmpty() || items.size() > MAX_ITEMS
                || new HashSet<>(selected).size() != selected.size()
                || new HashSet<>(items).size() != items.size())
            throw new IllegalArgumentException("Invalid query scope or targets");

        StringBuilder geometry = new StringBuilder();
        Set<String> available = new HashSet<>();
        List<MaterialArea> selectedAreas = new ArrayList<>();
        for (MaterialArea area : catalog) {
            if (!area.enabled) continue;
            if (!area.withinLimits() || !available.add(area.id) || available.size() > MAX_REGIONS)
                throw new IllegalArgumentException("Invalid enabled regions");
            if (area.minX < -30000000 || area.maxX > 30000000
                    || area.minZ < -30000000 || area.maxZ > 30000000
                    || area.minY < -2048 || area.maxY > 2047)
                throw new IllegalArgumentException("Invalid coordinates");
            if (selected.contains(area.id)) selectedAreas.add(area);
            if (geometry.length() != 0) geometry.append(';');
            geometry.append(area.id).append(',').append(area.dimension).append(',')
                    .append(area.minX).append(',').append(area.minY).append(',').append(area.minZ).append(',')
                    .append(area.maxX).append(',').append(area.maxY).append(',').append(area.maxZ);
            if (geometry.length() > MAX_REGION_TEXT) throw new IllegalArgumentException("Region data too large");
        }
        if (!available.containsAll(selected)) throw new IllegalArgumentException("Unavailable selected region");
        for (String id : items) {
            if (id == null || id.length() > 128 || !id.matches("[a-z0-9._-]+:[a-z0-9/._-]+"))
                throw new IllegalArgumentException("Invalid item identifier");
        }
        String itemText = String.join(",", items);
        if (itemText.length() > MAX_ITEM_TEXT) throw new IllegalArgumentException("Item data too large");
        return new Request(geometry.toString(), String.join(",", selected), itemText, items, locate,
                selectedAreas, false, null, 0, 0, 0);
    }

    public static final class Location {
        public final String dimension;
        public final int x, y, z;
        public final Map<Integer, Long> matches;

        Location(String dimension, int x, int y, int z, Map<Integer, Long> matches) {
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.matches = Collections.unmodifiableMap(new LinkedHashMap<>(matches));
        }
    }

    /**
     * Validate bounded location rows against the requested area or server-defined nearby scope and totals.
     * 定位数据只能来自请求区域或服务端定义的附近范围，坐标不重复，数量不超过对应库存总数。
     */
    public static List<Location> decodeLocations(Request request, List<Long> totals, String encoded, boolean truncated) {
        if (request == null || totals == null || totals.size() != request.targets.size()
                || encoded == null || encoded.length() > MAX_LOCATION_TEXT)
            throw new IllegalArgumentException("Invalid location response");
        if (!request.locate) {
            if (!encoded.isEmpty() || truncated) throw new IllegalArgumentException("Unexpected locations");
            return Collections.emptyList();
        }
        long[] remaining = new long[totals.size()];
        for (int i = 0; i < remaining.length; i++) remaining[i] = totals.get(i);
        String[] rows = encoded.isEmpty() ? new String[0] : encoded.split(";", -1);
        if (rows.length > MAX_LOCATIONS) throw new IllegalArgumentException("Too many locations");
        List<Location> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String row : rows) {
            String[] fields = row.split(",", -1);
            if (fields.length < 5 || fields.length > 4 + remaining.length)
                throw new IllegalArgumentException("Invalid location row");
            String dimension = fields[0];
            int x = Integer.parseInt(fields[1]), y = Integer.parseInt(fields[2]), z = Integer.parseInt(fields[3]);
            if (!request.contains(dimension, x, y, z) || !seen.add(dimension + "," + x + "," + y + "," + z))
                throw new IllegalArgumentException("Location outside scope or duplicate");
            Map<Integer, Long> matches = new LinkedHashMap<>();
            for (int i = 4; i < fields.length; i++) {
                String[] match = fields[i].split(":", -1);
                if (match.length != 2 || !match[0].matches("[0-9]{1,3}") || !match[1].matches("[0-9]{1,19}"))
                    throw new IllegalArgumentException("Invalid match");
                int index = Integer.parseInt(match[0]);
                long count = Long.parseLong(match[1]);
                if (index >= remaining.length || count <= 0 || count > remaining[index]
                        || matches.putIfAbsent(index, count) != null)
                    throw new IllegalArgumentException("Invalid or duplicate material match");
                remaining[index] -= count;
            }
            result.add(new Location(dimension, x, y, z, matches));
        }
        if (!truncated) {
            for (long count : remaining) if (count != 0) throw new IllegalArgumentException("Incomplete location totals");
        }
        return Collections.unmodifiableList(result);
    }

    public static List<Long> decodeCounts(String counts, int expected) {
        if (counts == null || counts.length() > MAX_ITEMS * 20 || expected < 1 || expected > MAX_ITEMS)
            throw new IllegalArgumentException("Invalid response size");
        String[] fields = counts.split(",", -1);
        if (fields.length != expected) throw new IllegalArgumentException("Wrong item count");
        List<Long> result = new ArrayList<>();
        for (String field : fields) {
            if (!field.matches("[0-9]{1,19}")) throw new IllegalArgumentException("Invalid count");
            result.add(Long.parseLong(field));
        }
        return Collections.unmodifiableList(result);
    }
}
