package ddstweak.feature.tweakeroofly;

import ddstweak.config.Configs;
import fi.dy.masa.malilib.config.IConfigBoolean;
import fi.dy.masa.malilib.config.IConfigDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.apache.logging.log4j.LogManager;

/**
 * Completes Tweakeroo's horizontal flight deceleration when jump and sneak cancel.
 * 仅补齐跳跃与潜行同时按下时 Tweakeroo 遗漏的水平飞行减速。
 */
public final class TweakerooFlyDecelerationCompat {
    private static IConfigBoolean enabled;
    private static IConfigDouble factor;
    private static boolean resolved;

    private TweakerooFlyDecelerationCompat() {}

    public static void onTweakerooEarlyReturn() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !shouldDecelerate(
                Configs.Tweaks.TWEAKEROO_FLY_DECELERATION_COMPAT.getBooleanValue(),
                player.isCreative(), player.getAbilities().flying,
                minecraft.options.keyJump.isDown(), minecraft.options.keyShift.isDown(),
                player.zza, player.xxa) || !resolveConfigs() || !enabled.getBooleanValue()) {
            return;
        }

        // Read Tweakeroo's live value; preserve the vertical component.
        // 实时读取 Tweakeroo 系数，只衰减水平速度，垂直分量保持不变。
        double deceleration = factor.getDoubleValue();
        player.setDeltaMovement(decelerateHorizontal(player.getDeltaMovement(), deceleration));
    }

    static boolean shouldDecelerate(boolean compatEnabled, boolean creative, boolean flying, boolean jumping,
            boolean sneaking, float forward, float sideways) {
        return compatEnabled && creative && flying && jumping && sneaking
                && forward == 0.0F && sideways == 0.0F;
    }

    static Vec3 decelerateHorizontal(Vec3 velocity, double deceleration) {
        return new Vec3(velocity.x * deceleration, velocity.y, velocity.z * deceleration);
    }

    private static boolean resolveConfigs() {
        if (!resolved) {
            resolved = true;
            try {
                Object toggle = Class.forName("fi.dy.masa.tweakeroo.config.FeatureToggle")
                        .getField("TWEAK_CUSTOM_FLY_DECELERATION").get(null);
                Object value = Class.forName("fi.dy.masa.tweakeroo.config.Configs$Generic")
                        .getField("FLY_DECELERATION_FACTOR").get(null);
                if (toggle instanceof IConfigBoolean foundToggle && value instanceof IConfigDouble foundFactor) {
                    enabled = foundToggle;
                    factor = foundFactor;
                } else {
                    LogManager.getLogger("ddstweak").warn("Tweakeroo flight deceleration config types changed; DT compatibility disabled");
                }
            } catch (ReflectiveOperationException | LinkageError exception) {
                LogManager.getLogger("ddstweak").warn("Tweakeroo flight deceleration config unavailable; DT compatibility disabled", exception);
            }
        }
        return enabled != null && factor != null;
    }
}
