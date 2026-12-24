package ddstweak.feature.litematicareplace.runtime;

import net.fabricmc.loader.api.FabricLoader;
import ddstweak.DDSTweakReference;
import org.slf4j.LoggerFactory;

/**
 * Checks the optional mod before loading any class linked to its API.
 * 先检查可选模组，避免在缺失时链接其 API。
 */
public final class LitematicaReplaceAvailability {
    private LitematicaReplaceAvailability() {}

    public static String buildRevision() {
        var metadata = FabricLoader.getInstance().getModContainer(DDSTweakReference.MOD_ID).orElseThrow().getMetadata();
        var value = metadata.getCustomValue("dds-tweak:build_revision");
        return value == null ? "unknown" : value.getAsString();
    }

    public static void logBuild() {
        String game = installedVersion("minecraft");
        String version = installedVersion("litematica");
        LoggerFactory.getLogger("DDS Tweak/LitematicaReplace").info(
                "build={} route-schema=11 minecraft={} litematica={} malilib={} litematicaSupported={}",
                buildRevision(), game, version.isEmpty() ? "absent" : version,
                installedVersion("malilib"), supports(game, version));
    }

    public static boolean isSupported() {
        return supports(installedVersion("minecraft"), installedVersion("litematica"));
    }

    private static String installedVersion(String modId) {
        return FabricLoader.getInstance().getModContainer(modId)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    /** Stable patches between reviewed API endpoints; unknown versions fail closed. */
    public static boolean supports(String game, String version) {
        return switch (game) {
            case "1.21.11" -> inRange(version, "0.26.", 10, 17);
            case "26.1.2" -> inRange(version, "0.27.", 8, 15);
            case "26.2" -> inRange(version, "0.28.", 2, 9);
            case "26.3" -> inRange(version, "0.29.", 0, 2);
            // 0.30.2 declares Minecraft >=26.4 and fixes native material-list counting.
            // Keep the original 26.4 endpoint; do not open the superseded 0.30.1.
            case "26.4" -> "0.30.0".equals(version) || "0.30.2".equals(version);
            case "26.4.1" -> "0.30.2".equals(version);
            default -> false;
        };
    }

    private static boolean inRange(String version, String prefix, int minPatch, int maxPatch) {
        if (!version.startsWith(prefix)) return false;
        String patch = version.substring(prefix.length());
        if (!patch.matches("0|[1-9][0-9]?")) return false;
        int number = Integer.parseInt(patch);
        return number >= minPatch && number <= maxPatch;
    }
}
