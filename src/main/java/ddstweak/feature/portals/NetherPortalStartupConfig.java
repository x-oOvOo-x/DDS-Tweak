package ddstweak.feature.portals;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Reads only the baked-model setting before normal MaLiLib configuration initialization.
 * 在 MaLiLib 正常配置初始化前，仅恢复需要参与模型烘焙的设置。
 */
final class NetherPortalStartupConfig {
    private NetherPortalStartupConfig() {}

    static void load(Path file, Consumer<JsonElement> apply) {
        if (!Files.isReadable(file)) return;
        JsonElement root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            root = new JsonParser().parse(reader);
        } catch (IOException | RuntimeException failure) {
            throw new IllegalStateException("Cannot read DT settings: " + file, failure);
        }
        if (root == null || !root.isJsonObject()) {
            throw new IllegalStateException("Cannot read DT settings: " + file);
        }

        JsonElement visual = root.getAsJsonObject().get("Visual");
        if (visual == null || !visual.isJsonObject()) return;
        JsonElement value = visual.getAsJsonObject().get("netherPortalSideRendering");
        if (value != null) apply.accept(value);
    }
}
