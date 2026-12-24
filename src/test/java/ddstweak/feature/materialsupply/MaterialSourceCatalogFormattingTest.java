package ddstweak.feature.materialsupply;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class MaterialSourceCatalogFormattingTest {
    @TempDir Path directory;

    @Test void savesIndentedJsonAndPreservesCatalogData() throws IOException {
        MaterialSourceCatalog catalog = new MaterialSourceCatalog();
        MaterialArea area = MaterialArea.createContainer(
                "材料区域 1", "minecraft:overworld", 0, -60, 0);
        catalog.putArea(area);
        catalog.createGroup("主仓库", Collections.singletonList(area.id));

        Path file = directory.resolve("material-supply.json");
        catalog.save(file);

        String json = Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
        assertTrue(json.endsWith("\n"));
        assertTrue(json.contains("\n  \"areas\": ["));
        assertTrue(json.contains("\n    {\n      \"id\":"));
        assertTrue(json.contains("\n  \"groups\": ["));
        assertEquals(catalog.toJson(), MaterialSourceCatalog.load(file).toJson());
    }
}
