package ddstweak.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/** Shared JSON formatting for DDS Tweak-owned client files. */
public final class DdsTweakJsonFiles {
    private static final long MAX_FORMAT_BYTES = 8L * 1024 * 1024;
    private static final Gson PRETTY_WRITER = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .serializeNulls()
            .create();

    private DdsTweakJsonFiles() {}

    public static String prettyPrint(JsonElement value) {
        String json = PRETTY_WRITER.toJson(value);
        return json.replace("\r\n", "\n")
                .replace("\n", System.lineSeparator()) + System.lineSeparator();
    }

    /**
     * Reformat an existing JSON object without changing its data.
     * Invalid, oversized, non-object and symbolic-link files are left untouched.
     */
    public static boolean formatObjectFile(Path path, boolean preserveBackup) throws IOException {
        if (path == null || Files.isSymbolicLink(path)
                || !Files.isRegularFile(path) || !Files.isReadable(path)) {
            return false;
        }

        Path target = path.toAbsolutePath();
        if (Files.size(target) > MAX_FORMAT_BYTES) return false;

        byte[] original = Files.readAllBytes(target);
        String source;
        try {
            source = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(original))
                    .toString();
        } catch (CharacterCodingException invalidUtf8) {
            return false;
        }

        JsonElement value;
        try {
            value = new JsonParser().parse(source);
        } catch (RuntimeException invalidJson) {
            return false;
        }
        if (value == null || !value.isJsonObject()) return false;

        byte[] formatted = prettyPrint(value).getBytes(StandardCharsets.UTF_8);
        if (formatted.length > MAX_FORMAT_BYTES || Arrays.equals(original, formatted)) return false;

        Path backup = target.resolveSibling(target.getFileName() + ".bak");
        if (preserveBackup && !Files.exists(backup)) {
            Files.copy(target, backup);
        }

        Path temporary = Files.createTempFile(target.getParent(), ".dds-tweak-json-", ".tmp");
        try {
            Files.write(temporary, formatted);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
        return true;
    }
}
