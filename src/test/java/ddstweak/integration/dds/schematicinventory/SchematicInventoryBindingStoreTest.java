package ddstweak.integration.dds.schematicinventory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static ddstweak.integration.dds.schematicinventory.SchematicInventoryBinding.Mode.*;

final class SchematicInventoryBindingStoreTest {
    @TempDir Path directory;
    private final UUID player = UUID.randomUUID(), first = UUID.randomUUID(), second = UUID.randomUUID();
    private final String area = UUID.randomUUID().toString();

    @Test void roundTripKeepsManualAndExplicitNoneSeparateFromDefaultAuto() throws IOException {
        Path file = SchematicInventoryBindingStore.profilePath(directory, "server-a", "world-a", player);
        SchematicInventoryBindingStore empty = SchematicInventoryBindingStore.load(file);
        assertEquals(AUTO, empty.get(first).mode);
        SchematicInventoryBindingStore next = empty
                .withBinding(first, new SchematicInventoryBinding(MANUAL, Collections.singletonList(area)))
                .withBinding(second, new SchematicInventoryBinding(NONE, Collections.emptyList()));
        assertEquals(AUTO, empty.get(first).mode);
        next.save(file);
        String json = Files.readString(file);
        assertTrue(json.contains(System.lineSeparator() + "  \"bindings\": ["));
        assertTrue(json.endsWith(System.lineSeparator()));
        SchematicInventoryBindingStore restored = SchematicInventoryBindingStore.load(file);
        assertEquals(MANUAL, restored.get(first).mode);
        assertEquals(Collections.singletonList(area), restored.get(first).areaIds);
        assertEquals(NONE, restored.get(second).mode);
        restored.withBinding(first, new SchematicInventoryBinding(AUTO, Collections.emptyList())).save(file);
        assertEquals(AUTO, SchematicInventoryBindingStore.load(file).get(first).mode);
        assertEquals(NONE, SchematicInventoryBindingStore.load(file).get(second).mode);
    }

    @Test void deletedAreasAreRemovedWithoutRebindingNewIds() throws IOException {
        String retained = UUID.randomUUID().toString(), replacement = UUID.randomUUID().toString();
        UUID third = UUID.randomUUID(), defaultPlacement = UUID.randomUUID();
        var highlight = new SchematicInventoryBindingStore.Highlight(first, java.util.List.of("minecraft:stone"), null);
        var original = new SchematicInventoryBindingStore().withHighlight(highlight)
                .withBinding(first, new SchematicInventoryBinding(MANUAL, java.util.List.of(area, retained)))
                .withBinding(second, new SchematicInventoryBinding(MANUAL, java.util.List.of(area)))
                .withBinding(third, new SchematicInventoryBinding(NONE, java.util.List.of()));

        var cleaned = original.withoutMissingAreas(java.util.Set.of(retained, replacement));
        assertEquals(java.util.List.of(area, retained), original.get(first).areaIds);
        assertEquals(MANUAL, cleaned.get(first).mode);
        assertEquals(java.util.List.of(retained), cleaned.get(first).areaIds);
        assertEquals(NONE, cleaned.get(second).mode);
        assertEquals(NONE, cleaned.get(third).mode);
        assertEquals(AUTO, cleaned.get(defaultPlacement).mode);
        assertEquals(highlight, cleaned.highlight());
        assertSame(cleaned, cleaned.withoutMissingAreas(java.util.Set.of(retained, replacement)));

        Path file = directory.resolve("cleaned.json");
        cleaned.save(file);
        var restored = SchematicInventoryBindingStore.load(file);
        assertEquals(NONE, restored.get(second).mode);
        assertEquals(java.util.List.of(retained), restored.get(first).areaIds);
    }

    @Test void differentWorldServerAndPlayerNeverShareBindingFile() throws IOException {
        Path a = SchematicInventoryBindingStore.profilePath(directory, "server-a", "world-a", player);
        new SchematicInventoryBindingStore().withBinding(first,
                new SchematicInventoryBinding(NONE, Collections.emptyList())).save(a);
        for (Path other : Arrays.asList(
                SchematicInventoryBindingStore.profilePath(directory, "server-b", "world-a", player),
                SchematicInventoryBindingStore.profilePath(directory, "server-a", "world-b", player),
                SchematicInventoryBindingStore.profilePath(directory, "server-a", "world-a", second))) {
            assertNotEquals(a, other);
            assertEquals(AUTO, SchematicInventoryBindingStore.load(other).get(first).mode);
        }
        assertThrows(IllegalArgumentException.class,
                () -> SchematicInventoryBindingStore.profilePath(directory, "server-a", "", player));
    }

    @Test void corruptOrUnsupportedDataIsNotSilentlyReplaced() throws IOException {
        Path file = directory.resolve("bindings.json");
        for (String invalid : Arrays.asList(
                "{",
                "{\"format\":2,\"bindings\":[]}",
                "{\"format\":1,\"bindings\":[{\"placement\":\"" + first
                        + "\",\"mode\":\"MANUAL\",\"areas\":[]}]}",
                "{\"format\":1,\"bindings\":[{\"placement\":\"" + first
                        + "\",\"mode\":\"NONE\",\"areas\":[]},{\"placement\":\"" + first
                        + "\",\"mode\":\"NONE\",\"areas\":[]}]}")) {
            Files.writeString(file, invalid);
            assertThrows(IOException.class, () -> SchematicInventoryBindingStore.load(file));
            assertEquals(invalid, Files.readString(file));
        }
    }
    @Test void highlightStateSurvivesRestartAndBindingEditsWithoutSavingLocations() throws Exception {
        UUID placement = UUID.randomUUID();
        var highlight = new SchematicInventoryBindingStore.Highlight(placement,
                java.util.List.of("minecraft:stone", "minecraft:dirt"), "minecraft:stone");
        Path file = directory.resolve("highlight.json");
        new SchematicInventoryBindingStore().withHighlight(highlight)
                .withBinding(placement, new SchematicInventoryBinding(NONE, java.util.List.of())).save(file);
        var restored = SchematicInventoryBindingStore.load(file);
        assertEquals(highlight, restored.highlight());
        assertEquals(NONE, restored.get(placement).mode);
        assertThrows(IllegalArgumentException.class, () -> new SchematicInventoryBindingStore.Highlight(
                placement, java.util.List.of("minecraft:stone"), "minecraft:dirt"));
        restored.withHighlight(new SchematicInventoryBindingStore.Highlight(placement,
                highlight.materials(), null)).save(file);
        assertNull(SchematicInventoryBindingStore.load(file).highlight().focus());
    }
}
