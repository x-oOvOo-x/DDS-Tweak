package ddstweak.feature.tweakeroofly;

import org.junit.jupiter.api.Test;
import net.minecraft.world.phys.Vec3;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

final class TweakerooFlyDecelerationCompatTest {
    @Test void onlyOptedInCreativeFlightWithOpposingVerticalKeysAndNoHorizontalInputQualifies() {
        assertTrue(TweakerooFlyDecelerationCompat.shouldDecelerate(true, true, true, true, true, 0, 0));
        assertFalse(TweakerooFlyDecelerationCompat.shouldDecelerate(false, true, true, true, true, 0, 0));
        assertFalse(TweakerooFlyDecelerationCompat.shouldDecelerate(true, false, true, true, true, 0, 0));
        assertFalse(TweakerooFlyDecelerationCompat.shouldDecelerate(true, true, false, true, true, 0, 0));
        assertFalse(TweakerooFlyDecelerationCompat.shouldDecelerate(true, true, true, true, false, 0, 0));
        assertFalse(TweakerooFlyDecelerationCompat.shouldDecelerate(true, true, true, false, true, 0, 0));
        assertFalse(TweakerooFlyDecelerationCompat.shouldDecelerate(true, true, true, true, true, 1, 0));
        assertFalse(TweakerooFlyDecelerationCompat.shouldDecelerate(true, true, true, true, true, 0, -1));
    }

    @Test void horizontalDecelerationPreservesVerticalVelocityAndUsesConfiguredFactor() {
        Vec3 incoming = new Vec3(1.5D, -0.25D, -2.0D);
        Vec3 slowed = TweakerooFlyDecelerationCompat.decelerateHorizontal(incoming, 0.4D);
        assertEquals(0.6D, slowed.x, 1.0E-10D);
        assertEquals(-0.25D, slowed.y, 0.0D);
        assertEquals(-0.8D, slowed.z, 1.0E-10D);

        Vec3 stopped = TweakerooFlyDecelerationCompat.decelerateHorizontal(incoming, 0.0D);
        assertEquals(0.0D, stopped.x);
        assertTrue(stopped.z == 0.0D, "negative zero is physically zero horizontal velocity");
        assertEquals(incoming, TweakerooFlyDecelerationCompat.decelerateHorizontal(incoming, 1.0D));
    }

    @Test void toggleIsPersistedListedInIntegrationsAndTranslatedForAllSupportedLocales() throws Exception {
        String configs = Files.readString(Path.of("src/main/java/ddstweak/config/Configs.java"));
        String screen = Files.readString(Path.of("src/main/java/ddstweak/gui/DDSTweakConfigScreen.java"));
        String feature = Files.readString(Path.of("src/main/java/ddstweak/feature/tweakeroofly/TweakerooFlyDecelerationCompat.java"));

        assertTrue(configs.contains("TWEAKEROO_FLY_DECELERATION_COMPAT=MalilibCompat.bool(\"tweakerooFlyDecelerationCompat\",false,TWEAKS_KEY)"));
        String tweaks = configs.substring(configs.indexOf("public static final class Tweaks"),
                configs.indexOf("public static final List<IConfigBase> ALL="));
        String options = tweaks.substring(tweaks.indexOf("public static final List<IConfigBase> OPTIONS=ImmutableList.of("));
        assertTrue(options.contains("TWEAKEROO_FLY_DECELERATION_COMPAT,"),
                "The toggle must be registered in Tweaks.OPTIONS even after version preprocessing");
        String integrations = screen.substring(screen.indexOf("private static List<IConfigBase> integrationConfigs()"),
                screen.indexOf("private static List<IConfigBase> clientConfigs()"));
        int groupEnd = integrations.indexOf("sections.put(prefix+\"tweakeroo\",c);");
        int gate = integrations.lastIndexOf("//#if MC >= 12101",groupEnd);
        assertTrue(gate >= 0 && groupEnd > gate);
        String group = integrations.substring(gate,groupEnd);
        assertTrue(group.contains("if(loader.isModLoaded(\"tweakeroo\"))"));
        assertTrue(group.contains("c.add(Configs.Tweaks.TWEAKEROO_FLY_DECELERATION_COMPAT);"));
        assertTrue(group.contains("//#endif"));
        String features = screen.substring(screen.indexOf("private static List<IConfigBase> featureConfigs()"),
                screen.indexOf("private static List<IConfigBase> tweakConfigs()"));
        assertFalse(features.contains("TWEAKEROO_FLY_DECELERATION_COMPAT"));
        assertTrue(feature.contains("Configs.Tweaks.TWEAKEROO_FLY_DECELERATION_COMPAT.getBooleanValue()"));

        for (String language : new String[] {"en_us", "zh_cn", "zh_tw"}) {
            String json = Files.readString(Path.of("src/main/resources/assets/dds-tweak/lang/" + language + ".json"));
            com.google.gson.JsonObject root = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
            for (String variant : new String[] {"tweakerooFlyDecelerationCompat", "tweakerooflydecelerationcompat"}) {
                for (String part : new String[] {"name", "prettyName", "comment"}) {
                    String key = "dds-tweak.config.tweaks." + part + "." + variant;
                    assertTrue(root.has(key), language + " missing " + key);
                    assertFalse(root.get(key).getAsString().isBlank(), language + " blank " + key);
                }
            }
        }
    }

    @Test void optionalMixinAndVersionBoundaryAreRegistered() throws Exception {
        String plugin = Files.readString(Path.of("src/main/java/ddstweak/mixin/DdsTweakMixinConfigPlugin.java"));
        String registry = Files.readString(Path.of("src/main/resources/dds-tweak.mixins.json"));
        String build = Files.readString(Path.of("common.gradle"));
        String mixin = Files.readString(Path.of("src/main/java/ddstweak/mixin/integration/tweakeroo/TweakerooFlyDecelerationMixin.java"));
        assertTrue(plugin.contains("isModLoaded(\"tweakeroo\")"));
        assertTrue(registry.contains("integration.tweakeroo.TweakerooFlyDecelerationMixin"));
        assertTrue(build.contains("mcVersion < 1_21_01"));
        assertTrue(build.contains("unavailable.add('integration.tweakeroo.TweakerooFlyDecelerationMixin')"));
        assertTrue(mixin.contains("ordinal = 0"));
        assertTrue(mixin.contains("require = 0"));
    }
}
