package ddstweak.integration.dds.schematicinventory;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SchematicInventorySourceContractTest {
    private static String source(String path) throws Exception {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null && !Files.isRegularFile(dir.resolve("src/main/resources/dds-tweak.mixins.json")))
            dir = dir.getParent();
        assertNotNull(dir, "Missing source root");
        return Files.readString(dir.resolve(path));
    }

    @Test void integratedScanIsBoundedLoadedOnlyAndReadOnly() throws Exception {
        String code = source("src/main/java/ddstweak/integration/dds/schematicinventory/IntegratedServerInventoryScanner.java");
        assertTrue(code.contains("getChunkNow("));
        assertFalse(code.contains(".getChunk("));
        assertTrue(code.contains("CHUNKS_PER_STEP"));
        assertTrue(code.contains("CONTAINERS_PER_STEP"));
        assertTrue(code.contains("STEP_BUDGET_NANOS"));
        assertTrue(code.contains("canOpen(player)"));
        assertTrue(code.contains("getLootTable() != null"));
        assertTrue(code.contains("recordObservation(this, dimension, entity.getBlockPos().getX()"));
        assertTrue(code.contains("private static synchronized void recordObservation"));
        assertTrue(code.contains("if (current(job)) SchematicInventoryData.observe"));
        String counter = source("src/main/java/ddstweak/integration/dds/schematicinventory/InventoryStackCounter.java");
        assertTrue(counter.contains("stack.get(DataComponents.CONTAINER_LOOT) != null"));
        assertFalse(code.contains(".setItem("));
        assertFalse(code.contains(".removeItem("));
    }

    @Test void passiveCaptureRequiresEnabledAreaAndCompleteMenuMapping() throws Exception {
        String code = source("src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryPassiveCapture.java");
        assertTrue(code.contains("SchematicInventoryData.enabled()"));
        assertTrue(code.contains("catalog.activeAreas(dimension)"));
        assertTrue(code.contains("capture.complete()"));
        assertTrue(code.contains("getBlockEntity(entity.getBlockPos()) != entity"));
        assertTrue(code.contains("CompoundContainer"));
        assertTrue(code.contains("SchematicInventoryData.observe"));
    }

    @Test void singleplayerMenuProvenanceUsesRealServerMenuAndSessionChecks() throws Exception {
        String code = source("src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryMenuObservation.java");
        assertTrue(code.contains("player.containerMenu.containerId != menuId"));
        assertTrue(code.contains("slots.size() != size"));
        assertTrue(code.contains("mc.player.containerMenu != opened"));
        assertTrue(code.contains("world.getBlockEntity(pos) != entity"));
        assertTrue(code.contains("getChunkNow("));
        assertTrue(code.contains("getLootTable() != null"));
        assertTrue(code.contains("scope.contains(result.dimension()"));
        assertFalse(code.contains(".setItem("));
    }

    @Test void persistenceIsSingleplayerScopedBoundedAndUsesWallClockAge() throws Exception {
        String data = source("src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryData.java");
        String persistence = source("src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryPersistence.java");
        String index = source("src/main/java/ddstweak/integration/dds/schematicinventory/InventoryObservationIndex.java");
        assertTrue(data.contains("if (SchematicInventoryPersistence.tick(mc, OBSERVATIONS))"));
        assertTrue(data.contains("historicalRevision = -1"));
        assertTrue(data.contains("SchematicInventoryPersistence.detach(OBSERVATIONS)"));
        assertTrue(persistence.contains("MinecraftCompat.singleplayerWorldKey(mc)"));
        assertTrue(persistence.contains("MinecraftCompat.userProfileId(mc)"));
        assertTrue(persistence.contains("IntegratedServerInventoryScanner.reset();"));
        assertTrue(persistence.contains("MAX_FILE_BYTES"));
        assertTrue(persistence.contains("nowNanos - lastPruneNanos >= PRUNE_INTERVAL_NANOS"));
        assertTrue(index.contains("MAX_AGE_MILLIS"));
        assertTrue(persistence.contains("StandardCopyOption.ATOMIC_MOVE"));
        assertTrue(index.contains("observation.observedAtMillis()") || index.contains("observedAtMillis"));
        assertFalse(persistence.contains("getCurrentServer()"));
    }
    @Test void litematicaFallbackUsesSharedQueueAndDoesNotChangeSyncSettings() throws Exception {
        String provider = source("src/main/java/ddstweak/integration/dds/schematicinventory/LitematicaInventoryQueryProvider.java");
        String access = source("src/main/java/ddstweak/integration/dds/schematicinventory/LitematicaInventoryQueryAccess.java");
        String mixin = source("src/main/java/ddstweak/mixin/integration/litematica/EntityDataManagerMixin.java");
        String data = source("src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryData.java");
        assertTrue(provider.contains("ChunkStatus.FULL, false"));
        assertTrue(provider.contains("MAX_SCAN_CHUNKS"));
        assertTrue(provider.contains("MAX_CONTAINERS"));
        assertTrue(provider.contains("MAX_PENDING"));
        assertTrue(provider.contains("MAX_QUERY_DURATION_NANOS"));
        assertTrue(provider.contains("SUCCESS_REFRESH_INTERVAL_NANOS"));
        assertTrue(provider.contains("MAX_RETIRED_REQUESTS"));
        assertTrue(provider.contains("NO_SOURCE_COOLDOWN_NANOS"));
        assertTrue(provider.contains("!LitematicaInventoryQueryAccess.syncEnabled()"));
        assertTrue(provider.contains("ChunkAccess chunkAccess"));
        assertTrue(provider.contains("snapshotDimension"));
        assertTrue(provider.contains("completedDimension"));
        assertTrue(provider.contains("Source.SERVUX"));
        assertTrue(provider.contains("Source.VANILLA_NBT"));
        assertTrue(access.contains("tracker().schedulePendingBlockEntity(pos)"));
        assertFalse(access.contains("removeScheduledBlockEntity"));
        assertFalse(provider.contains("ENTITY_DATA_SYNC.setBooleanValue"));
        assertFalse(provider.contains("ENTITY_DATA_SYNC_BACKUP.setBooleanValue"));
        assertTrue(mixin.contains("requestServuxBlockEntityData"));
        assertTrue(mixin.contains("requestQueryBlockEntity"));
        assertTrue(mixin.contains("handleBlockEntityData"));
        assertTrue(mixin.contains("containsLenient(\"Items\")"));
        assertTrue(data.contains("LitematicaInventoryQueryProvider.request(mc, activeRequest)"));
    }

    @Test void nativeMaterialListIsIndependentAndLocalized() throws Exception {
        String configs = source("src/main/java/ddstweak/config/Configs.java");
        String gui = source("src/main/java/ddstweak/gui/DDSTweakConfigScreen.java");
        String data = source("src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryData.java");
        String list = source("src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryMaterialListClient.java");
        String mixins = source("src/main/resources/dds-tweak.mixins.json");
        assertTrue(configs.contains("bool(\"schematicInventoryEnabled\",false"));
        assertTrue(gui.contains("c.add(Configs.Tweaks.SCHEMATIC_INVENTORY_ENABLED)"));
        assertFalse(data.contains("SCHEMATIC_SUPPLY_ENABLED"));
        assertTrue(list.contains("availableForNativeList()"));
        assertFalse(list.contains(".setCountAvailable("));
        assertTrue(list.contains("dds$getPlacement()"));
        assertTrue(list.contains("getSelectedSchematicPlacement()"));
        assertTrue(list.contains("selected.getMaterialList()"));
        assertTrue(mixins.contains("integration.schematicinventory.MaterialListPlacementAccessor"));
        for (String locale : new String[] {"en_us", "zh_cn", "zh_tw"}) {
            String translations = source("src/main/resources/assets/dds-tweak/lang/" + locale + ".json");
            for (String key : new String[] {"name", "prettyName", "comment"})
                assertTrue(translations.contains("dds-tweak.config.tweaks." + key + ".schematicInventoryEnabled"));
            for (String key : new String[] {"bind", "auto", "manual", "none", "apply", "cancel",
                    "status", "partial_note", "save_failed", "invalid"})
                assertTrue(translations.contains("dds-tweak.schematic_inventory." + key));
        }
    }
    @Test void unconfirmedStockChangesOnlyTheAvailableCell() throws Exception {
        String list = source("src/main/java/ddstweak/integration/dds/schematicinventory/SchematicInventoryMaterialListClient.java");
        String row = source("src/main/java/ddstweak/mixin/integration/schematicinventory/MaterialInventoryRowMixin.java");
        assertTrue(list.contains("value.availableForNativeList()"));
        assertTrue(list.contains("value.unconfirmedDisplayLabel(current)"));
        assertTrue(list.contains("displayAvailable(value, confirmed, original)"));
        assertTrue(list.contains("new Availability(confirmed, displayed,"));
        assertTrue(row.contains("@ModifyArg(method = \"render\""));
        assertTrue(row.contains("ordinal = 7"));
        assertTrue(row.contains("displayAvailable(entry, original)"));
    }
}
