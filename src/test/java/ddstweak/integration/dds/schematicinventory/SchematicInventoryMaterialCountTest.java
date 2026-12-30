package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialArea;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialCount.Status.*;

final class SchematicInventoryMaterialCountTest {
    private final MaterialArea a = MaterialArea.create("A", "minecraft:overworld", 0, 0, 0, 1, 1, 1);
    private final MaterialArea b = MaterialArea.create("B", "minecraft:overworld", 2, 0, 0, 3, 1, 1);
    private final List<MaterialArea> catalog = Arrays.asList(a, b);
    private final InventoryQueryWire.Request request = query(a);
    private final long now = 10_000_000_000L;

    @Test void warehouseComposesWithOtherMaterialListContributors() {
        var complete = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 50, now));
        var partial = view(snapshot(SchematicInventorySnapshot.Coverage.PARTIAL, 50, now));
        assertEquals(80, complete.availableForNativeList(30));
        assertEquals(80, complete.availableForNativeList(10) + 20);
        assertEquals(-1, complete.availableForNativeList(-1));
        assertEquals(Integer.MAX_VALUE, complete.availableForNativeList(Integer.MAX_VALUE - 1));
        assertEquals(30, partial.availableForNativeList(30));
        assertEquals(80, partial.availableForHud(30, true));
        assertEquals(80, complete.availableForHud(80, true));
        assertEquals(80, complete.availableForHud(30, false));
        assertEquals(30, view(snapshot(SchematicInventorySnapshot.Coverage.HISTORICAL, 50, now))
                .availableForNativeList(30));
    }

    @Test void unconfirmedLabelsPreserveOtherMaterialListContributorsWithoutCreditingUnconfirmedStock() {
        var partial = view(snapshot(SchematicInventorySnapshot.Coverage.PARTIAL, 50, now));
        var historical = view(snapshot(SchematicInventorySnapshot.Coverage.HISTORICAL, 50, now));
        var stale = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 50, now - 5_000_000_000L));
        var complete = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 50, now));
        var unknown = SchematicInventoryMaterialCount.from(10, "minecraft:stone", request, null, now);

        assertEquals("≥80", partial.unconfirmedDisplayLabel(partial.availableForNativeList(30)));
        assertEquals("≥90", partial.unconfirmedDisplayLabel(partial.availableForNativeList(40)));
        assertEquals("80", historical.unconfirmedDisplayLabel(historical.availableForNativeList(30)));
        assertEquals("80", stale.unconfirmedDisplayLabel(stale.availableForNativeList(30)));
        assertEquals(30, partial.availableForNativeList(30));
        assertEquals(30, historical.availableForNativeList(30));
        assertEquals(30, stale.availableForNativeList(30));
        assertEquals(80, partial.availableForHud(30, true));
        assertEquals(30, historical.availableForHud(30, true));
        assertEquals(30, stale.availableForHud(30, true));
        assertNull(complete.unconfirmedDisplayLabel(80));
        assertNull(unknown.unconfirmedDisplayLabel(30));
        assertNull(partial.unconfirmedDisplayLabel(-1));
        assertNull(historical.unconfirmedDisplayLabel(-1));
        assertNull(stale.unconfirmedDisplayLabel(-1));
        assertEquals("≥" + Integer.MAX_VALUE, partial.unconfirmedDisplayLabel(Integer.MAX_VALUE - 1));
        assertEquals(String.valueOf(Integer.MAX_VALUE), historical.unconfirmedDisplayLabel(Integer.MAX_VALUE - 1));
        assertEquals(String.valueOf(Integer.MAX_VALUE), stale.unconfirmedDisplayLabel(Integer.MAX_VALUE - 1));
    }

    @Test void batchesPreserveDistinctMaterialIdsAndBothWireBounds() {
        List<String> input = new ArrayList<>();
        for (int i = 0; i < 300; i++)
            input.add("minecraft:item_" + i + "_" + "a".repeat(100));
        input.add(input.get(0));
        List<InventoryQueryWire.Request> batches =
                InventoryQueryWire.encodeBatches(catalog, Collections.singletonList(a.id), input);
        List<String> actual = new ArrayList<>();
        for (InventoryQueryWire.Request batch : batches) {
            assertTrue(batch.targets.size() <= InventoryQueryWire.MAX_ITEMS);
            assertTrue(batch.items.length() <= InventoryQueryWire.MAX_ITEM_TEXT);
            assertEquals(a.id, batch.scope);
            actual.addAll(batch.targets);
        }
        assertEquals(input.subList(0, 300), actual);
        assertTrue(InventoryQueryWire.encodeBatches(catalog, Collections.singletonList(a.id), Collections.emptyList()).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> InventoryQueryWire.encodeBatches(
                catalog, Collections.singletonList(a.id), Arrays.asList("minecraft:stone", "INVALID")));
    }

    @Test void completeAndPartialCountsStayDistinctAndNativeStockIsPreserved() {
        SchematicInventoryMaterialCount complete = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 50, now));
        assertEquals(COMPLETE, complete.status);
        assertEquals(60, complete.availableForDisplay());
        assertNull(complete.unconfirmedDisplayLabel());
        assertEquals(60, complete.availableForNativeList());
        assertTrue(complete.isPrepared(60));
        assertFalse(complete.isPrepared(61));
        SchematicInventoryMaterialCount partial = view(snapshot(SchematicInventorySnapshot.Coverage.PARTIAL, 50, now));
        assertEquals(PARTIAL, partial.status);
        assertEquals(60, partial.availableForDisplay());
        assertEquals("≥60", partial.unconfirmedDisplayLabel());
        assertEquals(10, partial.availableForNativeList());
        assertFalse(partial.isPrepared(60));
        assertTrue(partial.isPrepared(10));
    }

    @Test void sharedWarehouseObservationCanBeAppliedToSeparateGuiAndHudEntries() {
        var warehouse = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 130, now))
                .withNativeAvailable(0);
        var gui = warehouse.withNativeAvailable(0);
        var hud = warehouse.withNativeAvailable(1);
        assertEquals(130, gui.availableForNativeList());
        assertEquals(131, hud.availableForDisplay());
        assertEquals(0, Math.max(0, 7 - hud.availableForDisplay()));
        assertEquals(0, warehouse.nativeAvailable);
        assertEquals(COMPLETE, hud.status);
        var historical = view(snapshot(SchematicInventorySnapshot.Coverage.HISTORICAL, 130, now))
                .withNativeAvailable(1);
        assertEquals(1, historical.availableForDisplay());
        assertEquals("131", historical.unconfirmedDisplayLabel());
    }

    @Test void hudConfirmedStockClosesShortageEvenWithPartialCoverage() {
        var complete = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 50, now));
        var partial = view(snapshot(SchematicInventorySnapshot.Coverage.PARTIAL, 50, now));
        var historical = view(snapshot(SchematicInventorySnapshot.Coverage.HISTORICAL, 50, now));
        var stale = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 50, now - 5_000_000_000L));
        assertEquals(0, Math.max(0, 60 - complete.availableForDisplay()));
        assertEquals(0, Math.max(0, 60 - partial.availableForDisplay()));
        assertEquals(1, 61 - partial.availableForDisplay());
        assertEquals(50, 60 - historical.availableForDisplay());
        assertEquals(50, 60 - stale.availableForDisplay());
    }

    @Test void readyNoticeRequiresFreshCompleteWarehouseStockToCloseTheNativeShortfall() {
        SchematicInventoryMaterialCount complete = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 50, now));
        assertTrue(complete.warehouseCompletesRequirement(60));
        assertTrue(complete.warehouseCompletesRequirement(11));
        assertFalse(complete.warehouseCompletesRequirement(10));
        assertFalse(complete.warehouseCompletesRequirement(61));
        SchematicInventoryMaterialCount partial = view(snapshot(SchematicInventorySnapshot.Coverage.PARTIAL, 50, now));
        assertFalse(partial.warehouseCompletesRequirement(60));
        SchematicInventoryMaterialCount stale = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 50,
                now - 5_000_000_000L));
        assertFalse(stale.warehouseCompletesRequirement(11));
    }

    @Test void historyExpiryAndWrongScopeNeverConfirmWarehouseStock() {
        SchematicInventoryMaterialCount history = view(snapshot(SchematicInventorySnapshot.Coverage.HISTORICAL, 99, now));
        assertEquals(HISTORICAL, history.status);
        assertEquals(99, history.historicalWarehouse);
        assertEquals("109", history.unconfirmedDisplayLabel());
        assertEquals(10, history.availableForDisplay());
        assertFalse(history.isPrepared(11));
        assertFalse(history.hasEnoughForHighlight(11));
        SchematicInventoryMaterialCount expired = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 99, now - 5_000_000_000L));
        assertEquals(STALE, expired.status);
        assertEquals("109", expired.unconfirmedDisplayLabel());
        assertEquals(10, expired.availableForNativeList());
        assertFalse(expired.isPrepared(11));
        assertFalse(expired.hasEnoughForHighlight(11));
        assertEquals(10, expired.availableForDisplay());
        SchematicInventoryMaterialCount wrongScope = SchematicInventoryMaterialCount.from(10, "minecraft:stone",
                query(b), snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 99, now), now);
        assertEquals(UNKNOWN, wrongScope.status);
        assertFalse(wrongScope.hasEnoughForHighlight(11));
        assertNull(wrongScope.unconfirmedDisplayLabel());
        assertEquals(10, wrongScope.availableForNativeList());
        assertNull(SchematicInventoryMaterialCount.from(0, "minecraft:stone", request, null, now)
                .unconfirmedDisplayLabel());
        assertEquals(10, wrongScope.availableForDisplay());
    }

    @Test void allHighlightsSharePreparedStateAndDoNotTreatUnknownAsEnough() {
        var state = new SchematicInventoryHighlightState();
        var complete = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, 50, now));
        assertFalse(state.needsHighlight(request.stockScope(), 60, complete, now));
        assertTrue(state.needsHighlight(request.stockScope(), 61, complete, now));
        assertFalse(state.needsHighlight(request.stockScope(), 0, complete, now));
        var uncertain = view(snapshot(SchematicInventorySnapshot.Coverage.PARTIAL, 50, now));
        assertFalse(new SchematicInventoryHighlightState().needsHighlight(request.stockScope(), 60, uncertain, now));
        assertTrue(new SchematicInventoryHighlightState().needsHighlight(request.stockScope(), 61, uncertain, now));
        assertFalse(uncertain.isPrepared(60), "Partial stock must not change native list semantics");
    }

    @Test void reentryWaitsForBoundStockButNeverTreatsHistoryAsPrepared() {
        String scope = request.stockScope();
        var unknown = SchematicInventoryMaterialCount.from(0, "minecraft:stone", request, null, now);
        var history = view(snapshot(SchematicInventorySnapshot.Coverage.HISTORICAL, 100, now));
        var restored = new SchematicInventoryHighlightState();
        assertFalse(restored.needsHighlight(scope, 64, unknown, now));
        assertFalse(restored.needsHighlight(scope, 64, history, now + 1));
        assertFalse(restored.needsHighlight(scope, 64, count(0, 64, now, now + 2, now + 2), now + 2));
        assertTrue(restored.needsHighlight(scope, 64, count(0, 63, now + 3, now + 3, now + 3), now + 3));

        var insufficient = new SchematicInventoryHighlightState();
        assertFalse(insufficient.needsHighlight(scope, 64, unknown, now));
        assertTrue(insufficient.needsHighlight(scope, 64, count(0, 1, now, now + 1, now + 1), now + 1));

        var noResponse = new SchematicInventoryHighlightState();
        assertFalse(noResponse.needsHighlight(scope, 64, unknown, now));
        assertTrue(noResponse.needsHighlight(scope, 64, unknown, now + SchematicInventoryHighlightState.MAX_WAIT));
        assertTrue(new SchematicInventoryHighlightState().needsHighlight(null, 64, unknown, now));
    }

    @Test void transferringPreparedMaterialsWaitsForPostTransferWarehouseObservation() {
        var state = new SchematicInventoryHighlightState();
        String scope = request.stockScope();
        long t = now;
        assertFalse(state.needsHighlight(scope, 64, count(64, 0, t, t, t), t));
        long moved = t + 1_000_000_000L;
        var oldStock = count(0, 0, t, t, moved);
        assertFalse(oldStock.isPrepared(64));
        assertFalse(state.needsHighlight(scope, 64, oldStock, moved));
        long response = moved + 1_000_000_000L;
        assertFalse(state.needsHighlight(scope, 64, count(0, 0, t, response, response), response));
        long fresh = response + 1_000_000_000L;
        assertFalse(state.needsHighlight(scope, 64, count(0, 64, response, fresh, fresh), fresh));

        long loss = fresh + 1_000_000_000L;
        assertTrue(state.needsHighlight(scope, 64, count(0, 63, fresh, loss, loss), loss));
    }

    @Test void expiredPreparedDisplayWaitsButRealShortagesAndScopeChangesRecover() {
        var state = new SchematicInventoryHighlightState();
        String scope = request.stockScope();
        assertFalse(state.needsHighlight(scope, 64, count(0, 64, now, now, now), now));
        long expired = now + 5_000_000_000L;
        var stale = count(0, 64, now, now, expired);
        assertFalse(stale.isPrepared(64));
        assertFalse(state.needsHighlight(scope, 64, stale, expired));
        assertTrue(state.needsHighlight(scope, 65, stale, expired));
        assertFalse(state.needsHighlight(scope, 64, count(0, 64, expired, expired, expired), expired));
        assertFalse(state.needsHighlight(query(b).stockScope(), 64,
                SchematicInventoryMaterialCount.from(0, "minecraft:stone", null, null, expired), expired));
        assertTrue(state.needsHighlight(query(b).stockScope(), 64,
                count(0, 0, expired, expired, expired), expired));
    }

    @Test void transferVerificationHasABoundedWaitAndRestoresActualShortage() {
        var state = new SchematicInventoryHighlightState();
        String scope = request.stockScope();
        assertFalse(state.needsHighlight(scope, 64, count(64, 0, now, now, now), now));
        long moved = now + 1_000_000_000L;
        var oldStock = count(0, 0, now, now, moved);
        assertFalse(state.needsHighlight(scope, 64, oldStock, moved));
        long fresh = moved + 1_000_000_000L;
        assertTrue(state.needsHighlight(scope, 64, count(0, 0, moved, fresh, fresh), fresh));
        assertFalse(state.needsHighlight(scope, 64, count(64, 0, fresh, fresh, fresh), fresh));
        long again = fresh + 1_000_000_000L;
        assertFalse(state.needsHighlight(scope, 64, count(0, 0, fresh, fresh, again), again));
        long deadline = again + SchematicInventoryHighlightState.MAX_WAIT;
        assertTrue(state.needsHighlight(scope, 64, count(0, 0, fresh, fresh, deadline), deadline));
    }

    private static SchematicInventoryMaterialCount count(int nativeCount, long warehouse, long start, long received, long now) {
        return SchematicInventoryMaterialCount.fromObservation(nativeCount, warehouse,
                SchematicInventorySnapshot.Coverage.COMPLETE, start, received, now);
    }

    @Test void availabilitySaturatesWithoutOverflow() {
        SchematicInventoryMaterialCount huge = view(snapshot(SchematicInventorySnapshot.Coverage.COMPLETE, Long.MAX_VALUE, now));
        assertEquals(Integer.MAX_VALUE, huge.availableForDisplay());
        assertTrue(huge.isPrepared(Long.MAX_VALUE));
    }

    private InventoryQueryWire.Request query(MaterialArea area) {
        return InventoryQueryWire.encode(catalog, Collections.singletonList(area.id),
                Collections.singletonList("minecraft:stone"));
    }

    private SchematicInventorySnapshot snapshot(SchematicInventorySnapshot.Coverage coverage, long count, long received) {
        return new SchematicInventorySnapshot(request,
                coverage == SchematicInventorySnapshot.Coverage.HISTORICAL
                        ? SchematicInventorySnapshot.Source.HISTORICAL : SchematicInventorySnapshot.Source.CDA,
                coverage, Collections.singletonList(count), Collections.emptyList(), false, received, received);
    }

    private SchematicInventoryMaterialCount view(SchematicInventorySnapshot snapshot) {
        return SchematicInventoryMaterialCount.from(10, "minecraft:stone", request, snapshot, now);
    }
}
