package ddstweak.feature;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CommandSuggestionPlayerPriorityContractTest {
    private static String read(String path) throws Exception { return Files.readString(Path.of(path)); }

    @Test void configAndGuiAreRegistered() throws Exception {
        String configs = read("src/main/java/ddstweak/config/Configs.java");
        String screen = read("src/main/java/ddstweak/gui/DDSTweakConfigScreen.java");
        assertTrue(configs.contains("COMMAND_SUGGESTION_PLAYER_PRIORITY=MalilibCompat.bool(\"commandSuggestionPlayerPriority\",false,TWEAKS_KEY)"));
        assertTrue(configs.contains("COMMAND_SUGGESTION_PLAYER_PRIORITY,"));
        String tweaks = screen.substring(screen.indexOf("private static List<IConfigBase> tweakConfigs()"),
                screen.indexOf("private static List<IConfigBase> visualConfigs()"));
        assertTrue(tweaks.contains("c.add(Configs.Tweaks.COMMAND_SUGGESTION_PLAYER_PRIORITY);"));
    }

    @Test void minVersionAndMixinAreDeclared() throws Exception {
        JsonObject root = JsonParser.parseString(read("config/version-capability-boundaries.json")).getAsJsonObject();
        boolean present = false;
        for (com.google.gson.JsonElement entry : root.getAsJsonArray("features")) {
            JsonObject feature = entry.getAsJsonObject();
            if ("commandSuggestionPlayerPriority".equals(feature.get("id").getAsString())) {
                present = true;
                assertEquals(11605, feature.get("minMcVersionCode").getAsInt());
            }
        }
        assertTrue(present);
        assertTrue(read("src/main/resources/dds-tweak.mixins.json")
                .contains("feature.commandsuggestions.CommandSuggestionsPriorityMixin"));
    }

    @Test void allLocalesContainReadableLabels() throws Exception {
        for (String locale : new String[]{"en_us", "zh_cn", "zh_tw"}) {
            JsonObject lang = JsonParser.parseString(read("src/main/resources/assets/dds-tweak/lang/" + locale + ".json")).getAsJsonObject();
            String key = "dds-tweak.config.tweaks.";
            String name = lang.get(key + "name.commandSuggestionPlayerPriority").getAsString();
            assertFalse(name.isBlank());
            assertEquals(name, lang.get(key + "prettyName.commandSuggestionPlayerPriority").getAsString());
            String tip = lang.get(key + "comment.commandSuggestionPlayerPriority").getAsString();
            assertTrue(tip.codePointCount(0, tip.length()) <= ("en_us".equals(locale) ? 80 : 40));
            // Pre-1.21 MaLiLib normalizes config keys to lowercase; assert that shipped keys exist.
            // 旧版 MaLiLib 将键名转为小写，必须覆盖实际运行时查找的键。
            assertEquals(name, lang.get(key + "prettyName.commandsuggestionplayerpriority").getAsString());
            assertEquals(tip, lang.get(key + "comment.commandsuggestionplayerpriority").getAsString());
        }
    }

    @Test void legacyLookupCoversEveryActivePre121Target() throws Exception {
        String compat = read("src/main/java/ddstweak/platform/malilib/MalilibCompat.java");
        assertTrue(compat.contains("name.toLowerCase(Locale.ROOT)"));
        assertTrue(compat.contains("MC > 12006"));
        assertTrue(compat.contains("key(prefix,\"prettyName\",name)"));
        assertTrue(compat.contains("key(prefix,\"comment\",name)"));
        com.google.gson.JsonObject settings = JsonParser.parseString(read("settings.json")).getAsJsonObject();
        java.util.Set<String> legacyTargets = new java.util.HashSet<>();
        for (com.google.gson.JsonElement element : settings.getAsJsonArray("activeVersions")) {
            String version = element.getAsString();
            String[] numbers = version.split("\\.");
            int code = Integer.parseInt(numbers[0]) * 10000 + Integer.parseInt(numbers[1]) * 100
                    + (numbers.length > 2 ? Integer.parseInt(numbers[2]) : 0);
            if (code >= 11605 && code <= 12006) legacyTargets.add(version);
        }
        assertEquals(java.util.Set.of(
                "1.16.5", "1.17.1", "1.18.2", "1.19.4",
                "1.20.1", "1.20.2", "1.20.4", "1.20.6"), legacyTargets);
    }

    @Test void vanillaInputAndServerSuggestionsAreNotReplaced() throws Exception {
        String mixin = read("src/main/java/ddstweak/mixin/feature/commandsuggestions/CommandSuggestionsPriorityMixin.java");
        assertTrue(mixin.contains("sortSuggestions"));
        assertTrue(mixin.contains("PlayerIdentityResolver.resolve(uuid)"));
        assertTrue(mixin.contains("if (previous != null) return;"),
                "Duplicate case-insensitive GameProfile names must fall back, regardless of fake/real flags");
        assertTrue(mixin.contains("ddstweak$isPlayerTarget"));
        assertFalse(mixin.contains("keyPressed("));
        assertFalse(mixin.contains("mouseClicked("));
        assertFalse(mixin.contains("sendCommand("));
    }
}
