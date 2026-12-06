package ddstweak.config;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

final class DdsTweakJsonFilesTest {
    @TempDir Path directory;

    @Test void formatsJsonObjectAndPreservesOriginalBackup() throws Exception {
        Path file = directory.resolve("settings.json");
        String compact = "{\"name\":\"新的世界\",\"enabled\":true,\"nullable\":null}";
        Files.write(file, compact.getBytes(StandardCharsets.UTF_8));

        assertTrue(DdsTweakJsonFiles.formatObjectFile(file, true));

        String formatted = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        assertTrue(formatted.contains(System.lineSeparator() + "  \"name\""));
        assertTrue(formatted.endsWith(System.lineSeparator()));
        assertTrue(formatted.contains("\"nullable\": null"));
        assertEquals(new JsonParser().parse(compact), new JsonParser().parse(formatted));
        assertEquals(compact, new String(Files.readAllBytes(
                file.resolveSibling("settings.json.bak")), StandardCharsets.UTF_8));
        assertFalse(DdsTweakJsonFiles.formatObjectFile(file, true));
    }

    @Test void doesNotReplaceAnExistingBackup() throws Exception {
        Path file = directory.resolve("carpet-rules.json");
        Path backup = file.resolveSibling("carpet-rules.json.bak");
        Files.write(file, "{\"version\":1}".getBytes(StandardCharsets.UTF_8));
        Files.write(backup, "previous backup".getBytes(StandardCharsets.UTF_8));

        assertTrue(DdsTweakJsonFiles.formatObjectFile(file, true));

        assertEquals("previous backup", new String(Files.readAllBytes(backup), StandardCharsets.UTF_8));
    }

    @Test void malformedAndNonObjectFilesAreLeftUntouched() throws Exception {
        Path array = directory.resolve("array.json");
        Files.write(array, "[1,2,3]".getBytes(StandardCharsets.UTF_8));
        assertFalse(DdsTweakJsonFiles.formatObjectFile(array, true));
        assertEquals("[1,2,3]", new String(Files.readAllBytes(array), StandardCharsets.UTF_8));

        Path malformed = directory.resolve("broken.json");
        Files.write(malformed, "{broken".getBytes(StandardCharsets.UTF_8));
        assertFalse(DdsTweakJsonFiles.formatObjectFile(malformed, true));
        assertEquals("{broken", new String(Files.readAllBytes(malformed), StandardCharsets.UTF_8));
    }

    @Test void invalidUtf8IsLeftUntouchedWithoutCreatingBackup() throws Exception {
        Path file = directory.resolve("invalid-utf8.json");
        byte[] invalid = {'{', '"', 'x', '"', ':', '"', (byte) 0xC3, '"', '}'};
        Files.write(file, invalid);

        assertFalse(DdsTweakJsonFiles.formatObjectFile(file, true));

        assertArrayEquals(invalid, Files.readAllBytes(file));
        assertFalse(Files.exists(file.resolveSibling("invalid-utf8.json.bak")));
    }
}
