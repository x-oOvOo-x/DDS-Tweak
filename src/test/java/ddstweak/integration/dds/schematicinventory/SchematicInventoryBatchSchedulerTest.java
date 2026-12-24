package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialArea;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryMaterialCount.Status.*;

final class SchematicInventoryBatchSchedulerTest {
    private final MaterialArea area = MaterialArea.create("A", "minecraft:overworld", 0, 0, 0, 1, 1, 1);
    private final InventoryQueryWire.Request first = request("minecraft:stone");
    private final InventoryQueryWire.Request second = request("minecraft:dirt");
    private final List<InventoryQueryWire.Request> batches = Arrays.asList(first, second);
    private final FakeProvider provider = new FakeProvider();
    private final SchematicInventoryBatchScheduler scheduler = new SchematicInventoryBatchScheduler(provider);
    private final Object session = new Object();
    private static final long SECOND = 1_000_000_000L;

    @Test void independentLocalLocationLaneCannotStarveOrCancelStockRefresh() {
        var locationProvider = new FakeProvider();
        var locationScheduler = new SchematicInventoryBatchScheduler(locationProvider);
        var nearby = InventoryQueryWire.encodeNearbyBatches("minecraft:overworld", 0, 0, 0,
                List.of("minecraft:stone")).get(0);
        scheduler.setDemand(session, List.of(first));
        locationScheduler.setDemand(session, List.of(nearby));
        scheduler.tick(SECOND);
        locationScheduler.tick(SECOND);
        provider.result = snapshot(first, 130, 2 * SECOND, false);
        scheduler.tick(2 * SECOND);
        scheduler.tick(5 * SECOND);
        assertEquals(first, provider.active);
        assertEquals(nearby, locationProvider.active);
        assertEquals(130, scheduler.material("minecraft:stone", 0, 5 * SECOND).availableForDisplay());
        provider.result = snapshot(first, 3, 6 * SECOND, false);
        scheduler.tick(6 * SECOND);
        assertEquals(3, scheduler.material("minecraft:stone", 0, 8 * SECOND).availableForDisplay());
        assertEquals(nearby, locationProvider.active);
        assertEquals(UNKNOWN, locationScheduler.material("minecraft:stone", 0, 8 * SECOND).status);
        locationScheduler.clear();
        assertEquals(3, scheduler.material("minecraft:stone", 0, 8 * SECOND).availableForDisplay());
    }

    @Test void serialBatchesKeepIndependentResultsAndFreshness() {
        scheduler.setDemand(session, batches);
        scheduler.tick(SECOND);
        assertEquals(first, provider.active);
        scheduler.tick(2 * SECOND);
        assertEquals(first, provider.active);
        provider.result = snapshot(first, 40, 2 * SECOND, false);
        scheduler.tick(2 * SECOND);
        assertNull(provider.active);
        assertEquals(50, scheduler.material("minecraft:stone", 10, 2 * SECOND).availableForDisplay());
        scheduler.tick(3 * SECOND);
        assertNull(provider.active);
        scheduler.tick(4 * SECOND);
        assertEquals(second, provider.active);
        provider.result = snapshot(second, 20, 4 * SECOND, false);
        scheduler.tick(4 * SECOND);
        assertEquals(20, scheduler.material("minecraft:dirt", 0, 4 * SECOND).availableForDisplay());
        assertEquals(STALE, scheduler.material("minecraft:stone", 10, 7 * SECOND).status);
        assertEquals(COMPLETE, scheduler.material("minecraft:dirt", 0, 7 * SECOND).status);
    }

    @Test void refreshStartsBeforeExpiryAndNeverOverwritesLastScanWithHistory() {
        scheduler.setDemand(session, List.of(first));
        scheduler.tick(SECOND);
        provider.result = snapshot(first, 576, 2 * SECOND, false);
        scheduler.tick(2 * SECOND);
        scheduler.tick(4 * SECOND);
        assertNull(provider.active);
        scheduler.tick(2 * SECOND + SchematicInventoryBatchScheduler.LIVE_REFRESH_INTERVAL);
        assertEquals(first, provider.active);
        assertEquals(576, scheduler.material("minecraft:stone", 0, 6 * SECOND).availableForNativeList());
        provider.result = snapshot(first, 12, 6 * SECOND, true);
        scheduler.tick(6 * SECOND);
        assertEquals("576", scheduler.material("minecraft:stone", 0, 7 * SECOND).unconfirmedDisplayLabel());
        assertFalse(scheduler.material("minecraft:stone", 0, 7 * SECOND).isPrepared(1));
        provider.result = snapshot(first, 0, 8 * SECOND, false);
        scheduler.tick(8 * SECOND);
        SchematicInventoryMaterialCount actualZero = scheduler.material("minecraft:stone", 0, 8 * SECOND);
        assertEquals(COMPLETE, actualZero.status);
        assertEquals(0, actualZero.availableForNativeList());
        assertNull(actualZero.unconfirmedDisplayLabel());
        scheduler.clear();
        assertNull(scheduler.material("minecraft:stone", 0, 8 * SECOND).unconfirmedDisplayLabel());
    }

    @Test void slowProvidersKeepSatisfiedHudRowsHiddenWithoutConfirmingStaleStock() {
        String id = "minecraft:stone";
        String scope = first.stockScope();
        for (var source : List.of(SchematicInventorySnapshot.Source.SERVUX,
                SchematicInventorySnapshot.Source.VANILLA_NBT)) {
            scheduler.setDemand(new Object(), List.of(first));
            scheduler.tick(SECOND);
            provider.result = new SchematicInventorySnapshot(first, source,
                    SchematicInventorySnapshot.Coverage.COMPLETE, List.of(60L), List.of(), false, SECOND, SECOND);
            scheduler.tick(SECOND);
            var fresh = scheduler.material(id, 4, SECOND);
            var row = SchematicInventoryHudFrame.ReadyRow.update(null, scope, fresh, 64, SECOND);
            assertNotNull(row);
            for (long time : List.of(6 * SECOND, 30 * SECOND)) {
                scheduler.tick(time);
                assertNull(provider.active);
                var stale = scheduler.material(id, 4, time);
                assertEquals(STALE, stale.status);
                assertEquals(4, stale.availableForNativeList());
                assertFalse(stale.isPrepared(64));
                assertSame(row, SchematicInventoryHudFrame.ReadyRow.update(row, scope, stale, 64, time));
                assertNull(SchematicInventoryHudFrame.ReadyRow.update(null, scope, stale, 64, time));
                assertNull(SchematicInventoryHudFrame.ReadyRow.update(row, "other", stale, 64, time));
                assertFalse(row.holds(stale, 65, time));
                assertFalse(row.holds(stale.withNativeAvailable(3), 64, time));
                assertFalse(row.holds(stale, 64, 36 * SECOND));
            }
            scheduler.tick(31 * SECOND);
            assertEquals(first, provider.active);
            provider.result = new SchematicInventorySnapshot(first, source,
                    SchematicInventorySnapshot.Coverage.COMPLETE, List.of(0L), List.of(), false,
                    31 * SECOND, 32 * SECOND);
            scheduler.tick(32 * SECOND);
            var missing = scheduler.material(id, 4, 32 * SECOND);
            assertNull(SchematicInventoryHudFrame.ReadyRow.update(row, scope, missing, 64, 32 * SECOND));
            assertEquals(60, 64 - missing.availableForDisplay());
        }
    }

    @Test void closingListPausesQueriesAndReopeningSameScopeReusesOnlyMatchingCache() {
        scheduler.setDemand(session, List.of(first));
        scheduler.tick(SECOND);
        provider.result = snapshot(first, 576, 2 * SECOND, false);
        scheduler.tick(2 * SECOND);
        scheduler.tick(5 * SECOND);
        assertEquals(first, provider.active);
        scheduler.pause();
        assertNull(provider.active);
        scheduler.tick(20 * SECOND);
        assertNull(provider.active);
        scheduler.setDemand(session, List.of(first));
        assertEquals("576", scheduler.material("minecraft:stone", 0, 20 * SECOND).unconfirmedDisplayLabel());
        assertFalse(scheduler.material("minecraft:stone", 0, 20 * SECOND).isPrepared(1));
        scheduler.tick(20 * SECOND);
        assertEquals(first, provider.active);
        scheduler.pause();
        scheduler.setDemand(session, List.of(second));
        assertEquals(UNKNOWN, scheduler.material("minecraft:stone", 0, 20 * SECOND).status);
        assertNull(scheduler.material("minecraft:dirt", 0, 20 * SECOND).unconfirmedDisplayLabel());
        scheduler.tick(20 * SECOND);
        assertEquals(second, provider.active);
        scheduler.pause();
        scheduler.setDemand(new Object(), List.of(second));
        assertEquals(UNKNOWN, scheduler.material("minecraft:dirt", 0, 20 * SECOND).status);
    }

    @Test void onePhysicalScanSuppliesAllBatchesAndOtherPlacements() {
        scheduler.setDemand(session, batches);
        scheduler.tick(SECOND);
        provider.result = snapshot(first, 576, 2 * SECOND, false);
        InventoryScopeStock.Accumulator scan = new InventoryScopeStock.Accumulator();
        scan.add(java.util.Map.of("minecraft:stone", 576L, "minecraft:dirt", 100L));
        provider.full = scan.finish(first, provider.result);
        scheduler.tick(2 * SECOND);
        assertEquals(100, scheduler.material("minecraft:dirt", 0, 2 * SECOND).availableForNativeList());
        scheduler.tick(4 * SECOND);
        assertNull(provider.active);
        scheduler.setDemand(session, List.of(second));
        assertEquals(100, scheduler.material("minecraft:dirt", 0, 4 * SECOND).availableForNativeList());
        scheduler.tick(4 * SECOND);
        assertNull(provider.active);
        scheduler.tick(5 * SECOND);
        assertEquals(second, provider.active);
    }

    @Test void slowPhysicalScanDoesNotImmediatelyRepeat() {
        SchematicInventorySnapshot slow = new SchematicInventorySnapshot(first,
                SchematicInventorySnapshot.Source.INTEGRATED_SERVER, SchematicInventorySnapshot.Coverage.COMPLETE,
                List.of(12L), List.of(), false, SECOND, 9 * SECOND);
        assertEquals(16 * SECOND, SchematicInventoryBatchScheduler.refreshInterval(slow));
    }

    @Test void overlappingTargetsReuseCdaCountsWithoutAddingOtherScopes() {
        scheduler.setDemand(session, List.of(first));
        scheduler.tick(SECOND);
        provider.result = snapshot(first, 576, 2 * SECOND, false);
        scheduler.tick(2 * SECOND);
        InventoryQueryWire.Request combined = InventoryQueryWire.encode(List.of(area), List.of(area.id),
                List.of("minecraft:stone", "minecraft:dirt"));
        scheduler.setDemand(session, List.of(combined));
        assertEquals(576, scheduler.material("minecraft:stone", 0, 3 * SECOND).availableForNativeList());
        assertEquals(UNKNOWN, scheduler.material("minecraft:dirt", 0, 3 * SECOND).status);
        MaterialArea other = MaterialArea.create("B", "minecraft:overworld", 4, 0, 0, 5, 1, 1);
        scheduler.setDemand(session, List.of(InventoryQueryWire.encode(List.of(other), List.of(other.id),
                List.of("minecraft:stone"))));
        assertEquals(UNKNOWN, scheduler.material("minecraft:stone", 0, 3 * SECOND).status);
        scheduler.setDemand(session, List.of(first));
        assertEquals(576, scheduler.material("minecraft:stone", 0, 3 * SECOND).availableForNativeList());
    }

    @Test void locationOnlyDemandDoesNotCreditOtherWarehousesToMaterialCounts() {
        MaterialArea other = MaterialArea.create("B", "minecraft:overworld", 4, 0, 0, 5, 1, 1);
        var locate = InventoryQueryWire.encode(List.of(area, other), List.of(other.id),
                List.of("minecraft:stone"), true);
        scheduler.setDemand(session, List.of(locate, first));
        scheduler.tick(SECOND);
        assertEquals(locate, provider.active);
        provider.result = new SchematicInventorySnapshot(locate, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.PARTIAL, List.of(4L),
                List.of(new InventoryQueryWire.Location("minecraft:overworld", 4, 0, 0,
                        java.util.Map.of(0, 4L))), true, SECOND, SECOND);
        scheduler.tick(SECOND);
        var located = scheduler.locations("minecraft:stone", SECOND);
        assertNotNull(located);
        assertEquals(SchematicInventorySnapshot.Coverage.PARTIAL, located.coverage);
        assertTrue(located.locationsTruncated);
        assertEquals(4, located.locations.get(0).x);
        assertEquals(UNKNOWN, scheduler.material("minecraft:stone", 0, SECOND).status);
        assertNull(scheduler.locations("minecraft:dirt", SECOND));
        scheduler.tick(3 * SECOND);
        assertEquals(first, provider.active);
        provider.result = snapshot(first, 2, 3 * SECOND, false);
        scheduler.tick(3 * SECOND);
        assertEquals(2, scheduler.material("minecraft:stone", 0, 3 * SECOND).availableForNativeList());
        assertNotNull(scheduler.locations("minecraft:stone", 6 * SECOND));
        assertNull(scheduler.locations("minecraft:stone", SECOND + SchematicInventoryBatchScheduler.LOCATION_DISPLAY_TTL));
        scheduler.pause();
        assertNull(scheduler.locations("minecraft:stone", 3 * SECOND));
    }

    @Test void changingLocationDemandDoesNotRestartAnActiveStockScan() {
        var locate = InventoryQueryWire.encode(List.of(area), List.of(area.id),
                List.of("minecraft:stone"), true);
        scheduler.setDemand(session, List.of(first));
        scheduler.tick(SECOND);
        scheduler.setDemand(session, List.of(first, locate));
        assertEquals(first, provider.active);
        provider.result = snapshot(first, 9, 2 * SECOND, false);
        scheduler.tick(2 * SECOND);
        assertEquals(9, scheduler.material("minecraft:stone", 0, 2 * SECOND).availableForNativeList());
        scheduler.tick(4 * SECOND);
        assertEquals(locate, provider.active);
        scheduler.setDemand(session, List.of(first));
        assertNull(provider.active);
        scheduler.tick(4 * SECOND);
        assertNull(provider.active);
        assertEquals(9, scheduler.material("minecraft:stone", 0, 4 * SECOND).availableForNativeList());
    }

    @Test void multipleLocationBatchesRetainResultsForAllRequiredMaterials() {
        var firstLocate = InventoryQueryWire.encode(List.of(area), List.of(area.id),
                List.of("minecraft:stone", "minecraft:dirt"), true);
        var secondLocate = InventoryQueryWire.encode(List.of(area), List.of(area.id),
                List.of("minecraft:iron_ingot", "minecraft:gold_ingot"), true);
        scheduler.setDemand(session, List.of(firstLocate, secondLocate));
        scheduler.tick(SECOND);
        assertEquals(firstLocate, provider.active);
        provider.result = new SchematicInventorySnapshot(firstLocate, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.COMPLETE, List.of(2L, 3L),
                List.of(new InventoryQueryWire.Location("minecraft:overworld", 0, 0, 0,
                        java.util.Map.of(0, 2L, 1, 3L))), false, 2 * SECOND, 2 * SECOND);
        scheduler.tick(2 * SECOND);
        assertEquals(1, scheduler.locations(2 * SECOND).size());

        scheduler.tick(4 * SECOND);
        assertEquals(secondLocate, provider.active);
        provider.result = new SchematicInventorySnapshot(secondLocate, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.COMPLETE, List.of(4L, 5L),
                List.of(new InventoryQueryWire.Location("minecraft:overworld", 1, 0, 0,
                        java.util.Map.of(0, 4L, 1, 5L))), false, 4 * SECOND, 4 * SECOND);
        scheduler.tick(4 * SECOND);
        List<SchematicInventorySnapshot> locations = scheduler.locations(4 * SECOND);
        assertEquals(2, locations.size());
        assertNotNull(scheduler.locations("minecraft:stone", 4 * SECOND));
        assertNotNull(scheduler.locations("minecraft:gold_ingot", 4 * SECOND));
        assertEquals(UNKNOWN, scheduler.material("minecraft:stone", 0, 4 * SECOND).status);
    }

    @Test void locationRefreshRetainsPreviousResultUntilReplacementOrRejection() {
        var locate = InventoryQueryWire.encode(List.of(area), List.of(area.id),
                List.of("minecraft:stone"), true);
        scheduler.setDemand(session, List.of(locate));
        scheduler.tick(SECOND);
        provider.result = new SchematicInventorySnapshot(locate, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.COMPLETE, List.of(1L),
                List.of(new InventoryQueryWire.Location("minecraft:overworld", 0, 0, 0,
                        java.util.Map.of(0, 1L))), false, SECOND, SECOND);
        scheduler.tick(SECOND);
        scheduler.tick(4 * SECOND);
        assertEquals(locate, provider.active);
        assertNotNull(scheduler.locations("minecraft:stone", 10 * SECOND));
        assertEquals(UNKNOWN, scheduler.material("minecraft:stone", 0, 10 * SECOND).status);
        provider.result = snapshot(locate, 0, 10 * SECOND, false);
        scheduler.tick(10 * SECOND);
        assertNull(scheduler.locations("minecraft:stone", 10 * SECOND));
        scheduler.tick(13 * SECOND);
        provider.result = new SchematicInventorySnapshot(locate, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.COMPLETE, List.of(1L),
                List.of(new InventoryQueryWire.Location("minecraft:overworld", 0, 0, 0,
                        java.util.Map.of(0, 1L))), false, 13 * SECOND, 13 * SECOND);
        scheduler.tick(13 * SECOND);
        scheduler.tick(16 * SECOND);
        provider.failed = true;
        scheduler.tick(17 * SECOND);
        assertNotNull(scheduler.locations("minecraft:stone", 17 * SECOND));
        scheduler.tick(20 * SECOND);
        assertEquals(locate, provider.active);
        provider.failed = true;
        provider.rejected = true;
        scheduler.tick(21 * SECOND);
        assertNull(scheduler.locations("minecraft:stone", 21 * SECOND));
    }

    @Test void nearbyMovementAndPartialResultsKeepPreviousPositiveLocations() {
        var firstArea = InventoryQueryWire.encodeNearbyBatches("minecraft:overworld", 0, 0, 0,
                List.of("minecraft:stone")).get(0);
        var moved = InventoryQueryWire.encodeNearbyBatches("minecraft:overworld", 1, 0, 0,
                List.of("minecraft:stone")).get(0);
        scheduler.setDemand(session, List.of(firstArea));
        scheduler.tick(SECOND);
        provider.result = new SchematicInventorySnapshot(firstArea, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.COMPLETE, List.of(1L),
                List.of(new InventoryQueryWire.Location("minecraft:overworld", 4, 0, 0,
                        java.util.Map.of(0, 1L))), false, SECOND, SECOND);
        scheduler.tick(SECOND);
        scheduler.setDemand(session, List.of(moved));
        assertNotNull(scheduler.locations("minecraft:stone", 2 * SECOND));
        scheduler.tick(3 * SECOND);
        assertEquals(moved, provider.active);
        provider.result = new SchematicInventorySnapshot(moved, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.PARTIAL, List.of(1L),
                List.of(new InventoryQueryWire.Location("minecraft:overworld", 20, 0, 0,
                        java.util.Map.of(0, 1L))), true, 3 * SECOND, 3 * SECOND);
        scheduler.tick(3 * SECOND);
        assertEquals(2, scheduler.locations(4 * SECOND).stream().mapToInt(v -> v.locations.size()).sum());
        scheduler.tick(6 * SECOND);
        provider.result = snapshot(moved, 0, 6 * SECOND, false);
        scheduler.tick(6 * SECOND);
        assertNull(scheduler.locations("minecraft:stone", 6 * SECOND));
    }

    @Test void multipleSlowBatchesRetainLocationForTheExpectedRotation() {
        var first = InventoryQueryWire.encodeNearbyBatches("minecraft:overworld", 0, 0, 0,
                List.of("minecraft:stone")).get(0);
        var second = InventoryQueryWire.encodeNearbyBatches("minecraft:overworld", 0, 0, 0,
                List.of("minecraft:dirt")).get(0);
        var third = InventoryQueryWire.encodeNearbyBatches("minecraft:overworld", 0, 0, 0,
                List.of("minecraft:gold_ingot")).get(0);
        scheduler.setDemand(session, List.of(first, second, third));
        scheduler.tick(SECOND);
        provider.result = new SchematicInventorySnapshot(first, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.COMPLETE, List.of(1L),
                List.of(new InventoryQueryWire.Location("minecraft:overworld", 0, 0, 0,
                        java.util.Map.of(0, 1L))), false, SECOND, SECOND);
        scheduler.tick(SECOND);
        assertNotNull(scheduler.locations("minecraft:stone", 170 * SECOND));
        assertNull(scheduler.locations("minecraft:stone", 301 * SECOND));
    }

    @Test void locationResultNeverSurvivesSessionReplacementOrHistory() {
        var locate = InventoryQueryWire.encode(List.of(area), List.of(area.id),
                List.of("minecraft:stone"), true);
        scheduler.setDemand(session, List.of(locate));
        scheduler.tick(SECOND);
        provider.result = snapshot(locate, 1, SECOND, true);
        scheduler.tick(SECOND);
        assertNull(scheduler.locations("minecraft:stone", SECOND));
        provider.result = new SchematicInventorySnapshot(locate, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.COMPLETE, List.of(1L),
                List.of(new InventoryQueryWire.Location("minecraft:overworld", 0, 0, 0,
                        java.util.Map.of(0, 1L))), false, SECOND, SECOND);
        scheduler.tick(SECOND);
        assertNotNull(scheduler.locations("minecraft:stone", SECOND));
        assertThrows(IllegalArgumentException.class,
                () -> scheduler.setDemand(session, List.of(locate, locate)));
        scheduler.setDemand(new Object(), List.of(locate));
        assertNull(scheduler.locations("minecraft:stone", SECOND));
    }

    @Test void historyDoesNotFinishActiveBatchAndFailureAdvancesWithoutRetryStorm() {
        scheduler.setDemand(session, batches);
        scheduler.tick(SECOND);
        provider.result = snapshot(first, 90, SECOND, true);
        scheduler.tick(2 * SECOND);
        assertEquals(first, provider.active);
        assertEquals(HISTORICAL, scheduler.material("minecraft:stone", 0, 2 * SECOND).status);
        provider.failed = true;
        scheduler.tick(3 * SECOND);
        scheduler.tick(5 * SECOND);
        assertEquals(second, provider.active);
        provider.failed = true;
        scheduler.tick(6 * SECOND);
        scheduler.tick(8 * SECOND);
        assertNull(provider.active);
    }

    @Test void sessionOrDemandReplacementDropsResultsAndCancelsInFlightWork() {
        scheduler.setDemand(session, batches);
        scheduler.tick(SECOND);
        provider.result = snapshot(first, 90, SECOND, false);
        scheduler.tick(2 * SECOND);
        scheduler.tick(4 * SECOND);
        assertEquals(second, provider.active);
        scheduler.setDemand(session, batches);
        assertEquals(second, provider.active);
        scheduler.setDemand(new Object(), batches);
        assertNull(provider.active);
        assertEquals(UNKNOWN, scheduler.material("minecraft:stone", 0, 4 * SECOND).status);
        assertThrows(IllegalArgumentException.class,
                () -> scheduler.setDemand(session, Arrays.asList(first, first)));
    }

    @Test void manualRefreshKeepsLocationsAndDoesNotRestartAnActiveScan() {
        var locate = InventoryQueryWire.encodeNearbyBatches("minecraft:overworld", 0, 0, 0,
                List.of("minecraft:stone")).get(0);
        scheduler.setDemand(session, List.of(locate, first));
        scheduler.tick(SECOND);
        provider.result = new SchematicInventorySnapshot(locate, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.COMPLETE, List.of(1L),
                List.of(new InventoryQueryWire.Location("minecraft:overworld", 0, 0, 0,
                        java.util.Map.of(0, 1L))), false, SECOND, SECOND);
        scheduler.tick(SECOND);
        scheduler.tick(3 * SECOND);
        assertEquals(first, provider.active);
        assertTrue(scheduler.requestRefresh(3 * SECOND));
        assertFalse(scheduler.requestRefresh(3 * SECOND));
        assertEquals(first, provider.active);
        assertNotNull(scheduler.locations("minecraft:stone", 3 * SECOND));
        provider.result = snapshot(first, 10, 4 * SECOND, false);
        scheduler.tick(4 * SECOND);
        scheduler.tick(5 * SECOND);
        assertNull(provider.active);
        scheduler.tick(6 * SECOND);
        assertEquals(locate, provider.active);
        assertFalse(scheduler.requestRefresh(6 * SECOND));
        assertNotNull(scheduler.locations("minecraft:stone", 6 * SECOND));
        provider.result = snapshot(locate, 0, 7 * SECOND, false);
        scheduler.tick(7 * SECOND);
        assertNull(scheduler.locations("minecraft:stone", 7 * SECOND));
        scheduler.tick(9 * SECOND);
        assertEquals(first, provider.active);
    }

    @Test void manualRefreshBypassesFreshStockCacheButReusesNewFullResult() {
        scheduler.setDemand(session, batches);
        scheduler.tick(SECOND);
        provider.result = snapshot(first, 10, SECOND, false);
        InventoryScopeStock.Accumulator scan = new InventoryScopeStock.Accumulator();
        scan.add(java.util.Map.of("minecraft:stone", 10L, "minecraft:dirt", 5L));
        provider.full = scan.finish(first, provider.result);
        scheduler.tick(SECOND);
        assertTrue(scheduler.requestRefresh(2 * SECOND));
        scheduler.tick(3 * SECOND);
        assertEquals(first, provider.active);
        assertEquals(5, scheduler.material("minecraft:dirt", 0, 3 * SECOND).availableForNativeList());
        provider.result = snapshot(first, 20, 3 * SECOND, false);
        scan = new InventoryScopeStock.Accumulator();
        scan.add(java.util.Map.of("minecraft:stone", 20L, "minecraft:dirt", 8L));
        provider.full = scan.finish(first, provider.result);
        scheduler.tick(3 * SECOND);
        scheduler.tick(5 * SECOND);
        assertNull(provider.active);
        assertEquals(8, scheduler.material("minecraft:dirt", 0, 5 * SECOND).availableForNativeList());
    }

    @Test void manualRefreshIsClearedOnPauseAndSessionReplacement() {
        scheduler.setDemand(session, batches);
        assertTrue(scheduler.requestRefresh(SECOND));
        scheduler.pause();
        assertFalse(scheduler.requestRefresh(2 * SECOND));
        scheduler.setDemand(new Object(), batches);
        assertTrue(scheduler.requestRefresh(2 * SECOND));
        scheduler.clear();
        assertFalse(scheduler.requestRefresh(3 * SECOND));
        scheduler.tick(4 * SECOND);
        assertNull(provider.active);
    }

    @Test void recomputedShortagesRetainOnlyStillNeededLocationMatches() {
        var all = InventoryQueryWire.encodeNearbyBatches("minecraft:overworld", 0, 0, 0,
                List.of("minecraft:stone", "minecraft:dirt")).get(0);
        var dirt = InventoryQueryWire.encodeNearbyBatches("minecraft:overworld", 0, 0, 0,
                List.of("minecraft:dirt")).get(0);
        scheduler.setDemand(session, List.of(all, first));
        scheduler.tick(SECOND);
        provider.result = new SchematicInventorySnapshot(all, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.COMPLETE, List.of(5L, 8L),
                List.of(new InventoryQueryWire.Location("minecraft:overworld", 0, 0, 0,
                        java.util.Map.of(0, 5L, 1, 8L))), false, SECOND, SECOND);
        scheduler.tick(SECOND);
        scheduler.setDemand(session, List.of(dirt, first));
        assertNull(scheduler.locations("minecraft:stone", SECOND));
        assertNotNull(scheduler.locations("minecraft:dirt", SECOND));
        scheduler.setDemand(session, List.of(first));
        assertTrue(scheduler.locations(SECOND).isEmpty());
    }

    @Test void cachedFullAndPerItemStockPreserveObservationStartForTransferVerification() {
        scheduler.setDemand(session, List.of(first));
        scheduler.tick(SECOND);
        provider.result = new SchematicInventorySnapshot(first, SchematicInventorySnapshot.Source.CDA,
                SchematicInventorySnapshot.Coverage.COMPLETE, List.of(64L), List.of(), false, SECOND, 2 * SECOND);
        InventoryScopeStock.Accumulator scan = new InventoryScopeStock.Accumulator();
        scan.add(java.util.Map.of("minecraft:stone", 64L));
        provider.full = scan.finish(first, provider.result);
        scheduler.tick(2 * SECOND);
        assertEquals(SECOND, scheduler.material(first, "minecraft:stone", 0, 2 * SECOND).observedSinceNanos);
    }

    @Test void newBindingUsesOnlyItsOwnStockScopeBeforeDemandChanges() {
        scheduler.setDemand(session, List.of(first));
        scheduler.tick(SECOND);
        provider.result = snapshot(first, 100, SECOND, false);
        scheduler.tick(SECOND);
        MaterialArea other = MaterialArea.create("B", "minecraft:overworld", 8, 0, 0, 9, 1, 1);
        var newScope = InventoryQueryWire.encode(List.of(other), List.of(other.id), List.of("minecraft:stone"));
        assertTrue(scheduler.material(first, "minecraft:stone", 0, SECOND).isPrepared(50));
        assertFalse(scheduler.material(newScope, "minecraft:stone", 0, SECOND).isPrepared(50));
        assertFalse(newScope.contains("minecraft:overworld", 0, 0, 0));
        assertTrue(newScope.contains("minecraft:overworld", 8, 0, 0));
        assertFalse(newScope.contains("minecraft:the_nether", 8, 0, 0));
    }

    @Test void stuckProviderTimesOutAndWrongResponseCannotConfirmAnotherBatch() {
        scheduler.setDemand(session, batches);
        scheduler.tick(SECOND);
        provider.result = snapshot(second, 99, SECOND, false);
        scheduler.tick(2 * SECOND);
        assertEquals(UNKNOWN, scheduler.material("minecraft:stone", 0, 2 * SECOND).status);
        scheduler.tick(SECOND + SchematicInventoryBatchScheduler.BATCH_TIMEOUT);
        assertNull(provider.active);
        scheduler.tick(3 * SECOND + SchematicInventoryBatchScheduler.BATCH_TIMEOUT);
        assertEquals(second, provider.active);
    }

    private InventoryQueryWire.Request request(String item) {
        return InventoryQueryWire.encode(Collections.singletonList(area),
                Collections.singletonList(area.id), Collections.singletonList(item));
    }

    private static SchematicInventorySnapshot snapshot(InventoryQueryWire.Request request, long count,
                                                       long now, boolean historical) {
        return new SchematicInventorySnapshot(request,
                historical ? SchematicInventorySnapshot.Source.HISTORICAL : SchematicInventorySnapshot.Source.CDA,
                historical ? SchematicInventorySnapshot.Coverage.HISTORICAL : SchematicInventorySnapshot.Coverage.COMPLETE,
                Collections.singletonList(count), Collections.emptyList(), false, now, now);
    }

    private static final class FakeProvider implements SchematicInventoryBatchScheduler.Provider {
        InventoryQueryWire.Request active;
        SchematicInventorySnapshot result;
        InventoryScopeStock full;
        boolean failed, rejected;
        public void refresh(InventoryQueryWire.Request request) {
            if (active != null) assertEquals(active, request, "Parallel batch demand");
            active = request;
        }
        public SchematicInventorySnapshot snapshot(InventoryQueryWire.Request request) { return result; }
        public InventoryScopeStock scopeStock(InventoryQueryWire.Request request) { return full; }
        public boolean failed(InventoryQueryWire.Request request) { return failed; }
        public boolean locationRejected(InventoryQueryWire.Request request) { return rejected; }
        public void stop() { active = null; result = null; full = null; failed = false; rejected = false; }
    }
}
