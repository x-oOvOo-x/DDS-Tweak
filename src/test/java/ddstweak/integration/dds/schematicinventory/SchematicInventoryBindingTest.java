package ddstweak.integration.dds.schematicinventory;

import ddstweak.feature.materialsupply.MaterialArea;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryBinding.Mode.*;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryBinding.Status.*;

final class SchematicInventoryBindingTest {
    private final MaterialArea project = area("Project");
    private final MaterialArea warehouse = area("Warehouse");

    @Test void automaticUsesExactNameAndRejectsAmbiguity() {
        SchematicInventoryBinding binding = new SchematicInventoryBinding(AUTO, Collections.emptyList());
        assertEquals(project.id, binding.resolve("Project", Arrays.asList(project, warehouse)).areas.get(0).id);
        assertEquals(UNBOUND, binding.resolve("project", Arrays.asList(project, warehouse)).status);
        assertEquals(AMBIGUOUS, binding.resolve("Project", Arrays.asList(project, area("Project"))).status);
        assertEquals(DISABLED, binding.resolve("Project", Collections.singletonList(project.withEnabled(false))).status);
    }

    @Test void manualBindingSurvivesRenameAndVisibilityButNotDeletionOrDisable() {
        SchematicInventoryBinding binding = new SchematicInventoryBinding(MANUAL, Arrays.asList(project.id, warehouse.id));
        MaterialArea renamed = project.withName("Renamed").withVisible(false);
        SchematicInventoryBinding.Resolution result = binding.resolve("Other", Arrays.asList(renamed, warehouse));
        assertEquals(READY, result.status);
        assertEquals(Arrays.asList(renamed, warehouse), result.areas);
        assertEquals(INVALID, binding.resolve("Other", Collections.singletonList(warehouse)).status);
        assertEquals(DISABLED, binding.resolve("Other", Arrays.asList(renamed, warehouse.withEnabled(false))).status);
    }

    @Test void explicitNoneNeverFallsBackToAutomatic() {
        SchematicInventoryBinding binding = new SchematicInventoryBinding(NONE, Collections.emptyList());
        assertEquals(UNBOUND, binding.resolve("Project", Collections.singletonList(project)).status);
        assertTrue(binding.resolve("Project", Collections.singletonList(project)).areas.isEmpty());
    }

    @Test void rejectsMalformedAndDuplicateBindings() {
        assertThrows(IllegalArgumentException.class, () -> new SchematicInventoryBinding(MANUAL, Collections.emptyList()));
        assertThrows(IllegalArgumentException.class, () -> new SchematicInventoryBinding(AUTO, Collections.singletonList(project.id)));
        assertThrows(IllegalArgumentException.class, () -> new SchematicInventoryBinding(MANUAL, Arrays.asList(project.id, project.id)));
        assertThrows(IllegalArgumentException.class, () -> new SchematicInventoryBinding(MANUAL, Collections.singletonList("not-a-uuid")));
    }

    private static MaterialArea area(String name) {
        return MaterialArea.create(name, "minecraft:overworld", 0, 0, 0, 1, 1, 1);
    }
}
