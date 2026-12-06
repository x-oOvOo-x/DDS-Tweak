package ddstweak.feature.minihudbeacon;

//#if MC >= 11701
import ddstweak.config.Configs;
import ddstweak.feature.carpetrules.CarpetRuleCatalog;
import ddstweak.feature.carpetrules.CarpetRuleClientNetwork;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Supplies corrected bounds and player anchors to MiniHUD, without owning its rendering.
 * 仅修正 MiniHUD 的信标范围和玩家锚点，渲染仍归 MiniHUD。
 */
public final class MiniHudBeaconCompat {
    private static final CarpetRuleCatalog.RuleKey RULE =
            new CarpetRuleCatalog.RuleKey("carpet-dds-addition", "beaconChunkRange");
    private static Object freeCamFlag, placedRenderer, handheldRenderer;
    private static Method freeCamValue, placedRefresh, handheldRefresh;
    private static boolean freeCamLookupAttempted, rendererLookupAttempted;
    private static Object lastConnection;
    private static Object lastWorld;
    private static Boolean lastChunkRange, lastFreeCam;
    private static int lastX, lastY, lastZ, lastSlot = -1;
    private static boolean lastSneak;

    private MiniHudBeaconCompat() {}

    public static void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(MiniHudBeaconCompat::tick);
    }

    /** An absent, unknown or legacy-namespaced Carpet rule cannot enable an override. */
    public static boolean chunkRangeEnabled() {
        if (!Configs.Visual.MINIHUD_CDA_BEACON_RANGE.getBooleanValue()) return false;
        CarpetRuleCatalog catalog = CarpetRuleClientNetwork.catalog();
        if (!catalog.isReady()) return false;
        CarpetRuleCatalog.RemoteRule rule = catalog.get(RULE);
        return rule != null && rule.managerExplicit() && "true".equals(rule.value());
    }

    public static boolean freeCameraEnabled() {
        //#if MC >= 11802
        if (!Configs.Visual.MINIHUD_FREE_CAMERA_BEACON_FIX.getBooleanValue()
                || !FabricLoader.getInstance().isModLoaded("tweakeroo")) return false;
        if (!freeCamLookupAttempted) {
            freeCamLookupAttempted = true;
            try {
                Class<?> cls = Class.forName("fi.dy.masa.tweakeroo.config.FeatureToggle");
                freeCamFlag = cls.getField("TWEAK_FREE_CAMERA").get(null);
                freeCamValue = cls.getMethod("getBooleanValue");
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // Optional Tweakeroo API unavailable: keep MiniHUD behavior unchanged.
            }
        }
        try {
            return freeCamFlag != null && Boolean.TRUE.equals(freeCamValue.invoke(freeCamFlag));
        } catch (ReflectiveOperationException | LinkageError ignored) {
            freeCamFlag = null;
            return false;
        }
        //#else
        //$$ return false;
        //#endif
    }

    public static Entity handheldAnchor(Entity original) {
        Minecraft mc = Minecraft.getInstance();
        // The CDA preview always uses the real player's chunk; the independent
        // free-camera fix also applies when CDA's server rule is disabled.
        return mc.player != null && (chunkRangeEnabled() || freeCameraEnabled())
                ? mc.player : original;
    }

    public static Vec3 cameraPosition(Minecraft mc) {
        //#if MC >= 260200
        //$$ return mc.gameRenderer.mainCamera().position();
        //#elseif MC >= 12111
        return mc.gameRenderer.getMainCamera().position();
        //#else
        //$$ return mc.gameRenderer.getMainCamera().getPosition();
        //#endif
    }

    public static AABB handheldBox(Level world, Entity anchor, int level, Minecraft mc) {
        if (!chunkRangeEnabled() || world == null || anchor == null || level < 1 || level > 4)
            return null;
        int[] heights = worldHeights(world);
        if (heights == null) return null;
        // Always use the actual player for CDA bounds, even if the optional
        // anchor injection in the upstream update method does not match.
        Entity player = mc.player != null ? mc.player : anchor;
        BeaconChunkGeometry.Bounds b = BeaconChunkGeometry.of(
                (int) Math.floor(player.getX()), (int) Math.floor(player.getZ()), level);
        Vec3 cam = cameraPosition(mc);
        return new AABB(b.minX - cam.x, heights[0] - cam.y, b.minZ - cam.z,
                b.maxX - cam.x, heights[1] - cam.y, b.maxZ - cam.z);
    }

    /** Geometry for a placed beacon in MiniHUD's original VBO coordinate frame. */
    public static double[] placedBox(double minX, double minY, double minZ,
                                     double maxX, double maxY, double maxZ,
                                     net.minecraft.core.BlockPos beaconPos) {
        if (!chunkRangeEnabled() || beaconPos == null) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        int[] heights = worldHeights(mc.level);
        if (heights == null) return null;
        return BeaconChunkGeometry.placedVertices(minX, minY, minZ, maxX, maxY, maxZ,
                beaconPos.getX(), beaconPos.getY(), beaconPos.getZ(),
                heights[0], heights[1]);
    }

    private static int[] worldHeights(Level world) {
        // Use calls remapped by Fabric instead of reflective strings.
        //#if MC >= 12103
        int minY = world.getMinY();
        int maxY = world.getMaxY() + 1;
        //#else
        //$$ int minY = world.getMinBuildHeight();
        //$$ int maxY = world.getMaxBuildHeight();
        //#endif
        return maxY > minY ? new int[] { minY, maxY } : null;
    }

    private static void tick(Minecraft mc) {
        if (!FabricLoader.getInstance().isModLoaded("minihud")) return;
        boolean chunk = chunkRangeEnabled();
        boolean freecam = freeCameraEnabled();
        if (lastWorld != mc.level) {
            refresh(true);
            lastWorld = mc.level;
            lastSlot = -1;
        }
        if (lastConnection != mc.getConnection() || lastChunkRange == null || lastChunkRange != chunk) {
            refresh(true);
            lastConnection = mc.getConnection();
            lastChunkRange = chunk;
        }
        if (lastFreeCam == null || lastFreeCam != freecam) {
            refresh(false);
            lastFreeCam = freecam;
        }
        if (mc.player == null || mc.level == null) {
            lastSlot = -1;
            return;
        }
        int x = (int) Math.floor(mc.player.getX());
        int y = (int) Math.floor(mc.player.getY());
        int z = (int) Math.floor(mc.player.getZ());
        //#if MC >= 12105
        int slot = mc.player.getInventory().getSelectedSlot();
        //#else
        //$$ int slot = mc.player.getInventory().selected;
        //#endif
        boolean sneak = mc.player.isShiftKeyDown();
        boolean moved = chunk
                ? Math.floorDiv(x, 16) != Math.floorDiv(lastX, 16)
                    || Math.floorDiv(z, 16) != Math.floorDiv(lastZ, 16)
                : x != lastX || y != lastY || z != lastZ;
        if (moved || slot != lastSlot || sneak != lastSneak) {
            refresh(false);
        }
        lastX = x; lastY = y; lastZ = z; lastSlot = slot; lastSneak = sneak;
    }

    private static void refresh(boolean placed) {
        if (!rendererLookupAttempted) {
            rendererLookupAttempted = true;
            try {
                Class<?> type = Class.forName(
                        "fi.dy.masa.minihud.renderer.OverlayRendererBeaconRange");
                placedRefresh = type.getMethod("setNeedsUpdate");
                // MiniHUD 1.17.1 exposes a static setNeedsUpdate() with no INSTANCE.
                // Later versions use the instance method inherited from BaseBlockRangeOverlay.
                if (!Modifier.isStatic(placedRefresh.getModifiers()))
                    placedRenderer = type.getField("INSTANCE").get(null);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                placedRenderer = null;
                placedRefresh = null;
                // Some historical MiniHUD releases did not have the beacon overlay.
            }
            try {
                Class<?> type = Class.forName(
                        "fi.dy.masa.minihud.renderer.OverlayRendererHandheldBeaconRange");
                handheldRenderer = type.getField("INSTANCE").get(null);
                handheldRefresh = type.getMethod("setNeedsUpdate");
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // Handheld preview was added later than placed beacon overlays.
            }
        }
        try {
            if (placed && placedRefresh != null) placedRefresh.invoke(placedRenderer);
            if (handheldRenderer != null) handheldRefresh.invoke(handheldRenderer);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            placedRenderer = null;
            handheldRenderer = null;
        }
    }
}
//#endif
