package ddstweak.integration.dds.playerinventory;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PlayerInventoryActionTooltipTextTest {
    private static final Path ROOT = Path.of("").toAbsolutePath();
    private static final Map<String, Map<String, String>> EXPECTED = expectedTranslations();

    @Test
    void allControlTooltipsExplainMouseGestureAndActionInEveryLocale() throws IOException {
        String screen = Files.readString(ROOT.resolve(
                "src/main/java/ddstweak/integration/dds/playerinventory/screen/UnifiedPlayerInventoryScreen.java"));
        for (Map.Entry<String, Map<String, String>> locale : EXPECTED.entrySet()) {
            Path path = ROOT.resolve("src/main/resources/assets/dds-tweak/lang/" + locale.getKey() + ".json");
            try (Reader reader = Files.newBufferedReader(path)) {
                JsonObject translations = JsonParser.parseReader(reader).getAsJsonObject();
                for (Map.Entry<String, String> translation : locale.getValue().entrySet()) {
                    String key = translation.getKey();
                    String context = locale.getKey() + " / " + key;
                    assertTrue(screen.contains("\"" + key + "\""), "Unused tooltip: " + context);
                    assertNotNull(translations.get(key), context);
                    assertEquals(translation.getValue(), translations.get(key).getAsString(), context);
                }
            }
        }
    }

    private static Map<String, Map<String, String>> expectedTranslations() {
        Map<String, Map<String, String>> locales = new LinkedHashMap<>();
        locales.put("zh_cn", Map.ofEntries(
                Map.entry("dds-tweak.fakeplayer.action.attack_interval_hint", "鼠标左键点击：假人周期攻击"),
                Map.entry("dds-tweak.fakeplayer.action.attack_interval_active_hint", "鼠标左键点击：停止假人周期攻击"),
                Map.entry("dds-tweak.fakeplayer.action.attack_continuous_hint", "鼠标左键点击：假人持续攻击"),
                Map.entry("dds-tweak.fakeplayer.action.attack_continuous_active_hint", "鼠标左键点击：停止假人持续攻击"),
                Map.entry("dds-tweak.fakeplayer.action.attack_once_hint", "鼠标右键点击：假人攻击一次"),
                Map.entry("dds-tweak.fakeplayer.action.use_interval_hint", "鼠标左键点击：假人周期使用"),
                Map.entry("dds-tweak.fakeplayer.action.use_interval_active_hint", "鼠标左键点击：停止假人周期使用"),
                Map.entry("dds-tweak.fakeplayer.action.use_continuous_hint", "鼠标左键点击：假人持续使用"),
                Map.entry("dds-tweak.fakeplayer.action.use_continuous_active_hint", "鼠标左键点击：停止假人持续使用"),
                Map.entry("dds-tweak.fakeplayer.action.use_once_hint", "鼠标右键点击：假人使用一次"),
                Map.entry("dds-tweak.fakeplayer.action.stop_all", "停止假人的全部动作"),
                Map.entry("dds-tweak.fakeplayer.action.drop_all", "丢出假人携带的全部物品"),
                Map.entry("dds-tweak.fakeplayer.action.disconnect", "退出假人"),
                Map.entry("dds-tweak.fakeplayer.ender.sneak", "假人潜行"),
                Map.entry("dds-tweak.fakeplayer.ender.unsneak", "取消假人潜行"),
                Map.entry("dds-tweak.fakeplayer.hotbar.select", "鼠标左键点击：选择假人快捷栏 %s"),
                Map.entry("dds-tweak.fakeplayer.interval.increase", "鼠标左键点击：增加 1 tick"),
                Map.entry("dds-tweak.fakeplayer.interval.decrease", "鼠标左键点击：减少 1 tick"),
                Map.entry("dds-tweak.fakeplayer.interval.tooltip", "鼠标左键点击：输入动作周期（tick），范围 %s-%s")));
        locales.put("en_us", Map.ofEntries(
                Map.entry("dds-tweak.fakeplayer.action.attack_interval_hint", "Left-click: Fake player attacks periodically"),
                Map.entry("dds-tweak.fakeplayer.action.attack_interval_active_hint", "Left-click: Stop periodic attack"),
                Map.entry("dds-tweak.fakeplayer.action.attack_continuous_hint", "Left-click: Fake player holds attack"),
                Map.entry("dds-tweak.fakeplayer.action.attack_continuous_active_hint", "Left-click: Stop continuous attack"),
                Map.entry("dds-tweak.fakeplayer.action.attack_once_hint", "Right-click: Fake player attacks once"),
                Map.entry("dds-tweak.fakeplayer.action.use_interval_hint", "Left-click: Fake player uses periodically"),
                Map.entry("dds-tweak.fakeplayer.action.use_interval_active_hint", "Left-click: Stop periodic use"),
                Map.entry("dds-tweak.fakeplayer.action.use_continuous_hint", "Left-click: Fake player holds use"),
                Map.entry("dds-tweak.fakeplayer.action.use_continuous_active_hint", "Left-click: Stop continuous use"),
                Map.entry("dds-tweak.fakeplayer.action.use_once_hint", "Right-click: Fake player uses once"),
                Map.entry("dds-tweak.fakeplayer.action.stop_all", "Stop all fake-player actions"),
                Map.entry("dds-tweak.fakeplayer.action.drop_all", "Drop all items carried by the fake player"),
                Map.entry("dds-tweak.fakeplayer.action.disconnect", "Disconnect the fake player"),
                Map.entry("dds-tweak.fakeplayer.ender.sneak", "Make the fake player sneak"),
                Map.entry("dds-tweak.fakeplayer.ender.unsneak", "Stop the fake player sneaking"),
                Map.entry("dds-tweak.fakeplayer.hotbar.select", "Left-click: Select fake-player hotbar slot %s"),
                Map.entry("dds-tweak.fakeplayer.interval.increase", "Left-click: Increase by 1 tick"),
                Map.entry("dds-tweak.fakeplayer.interval.decrease", "Left-click: Decrease by 1 tick"),
                Map.entry("dds-tweak.fakeplayer.interval.tooltip", "Left-click: Enter action interval in ticks, range %s-%s")));
        locales.put("zh_tw", Map.ofEntries(
                Map.entry("dds-tweak.fakeplayer.action.attack_interval_hint", "滑鼠左鍵點擊：假人週期攻擊"),
                Map.entry("dds-tweak.fakeplayer.action.attack_interval_active_hint", "滑鼠左鍵點擊：停止假人週期攻擊"),
                Map.entry("dds-tweak.fakeplayer.action.attack_continuous_hint", "滑鼠左鍵點擊：假人持續攻擊"),
                Map.entry("dds-tweak.fakeplayer.action.attack_continuous_active_hint", "滑鼠左鍵點擊：停止假人持續攻擊"),
                Map.entry("dds-tweak.fakeplayer.action.attack_once_hint", "滑鼠右鍵點擊：假人攻擊一次"),
                Map.entry("dds-tweak.fakeplayer.action.use_interval_hint", "滑鼠左鍵點擊：假人週期使用"),
                Map.entry("dds-tweak.fakeplayer.action.use_interval_active_hint", "滑鼠左鍵點擊：停止假人週期使用"),
                Map.entry("dds-tweak.fakeplayer.action.use_continuous_hint", "滑鼠左鍵點擊：假人持續使用"),
                Map.entry("dds-tweak.fakeplayer.action.use_continuous_active_hint", "滑鼠左鍵點擊：停止假人持續使用"),
                Map.entry("dds-tweak.fakeplayer.action.use_once_hint", "滑鼠右鍵點擊：假人使用一次"),
                Map.entry("dds-tweak.fakeplayer.action.stop_all", "停止假人的全部動作"),
                Map.entry("dds-tweak.fakeplayer.action.drop_all", "丟出假人攜帶的全部物品"),
                Map.entry("dds-tweak.fakeplayer.action.disconnect", "退出假人"),
                Map.entry("dds-tweak.fakeplayer.ender.sneak", "假人潛行"),
                Map.entry("dds-tweak.fakeplayer.ender.unsneak", "取消假人潛行"),
                Map.entry("dds-tweak.fakeplayer.hotbar.select", "滑鼠左鍵點擊：選擇假人快捷欄 %s"),
                Map.entry("dds-tweak.fakeplayer.interval.increase", "滑鼠左鍵點擊：增加 1 tick"),
                Map.entry("dds-tweak.fakeplayer.interval.decrease", "滑鼠左鍵點擊：減少 1 tick"),
                Map.entry("dds-tweak.fakeplayer.interval.tooltip", "滑鼠左鍵點擊：輸入動作週期（tick），範圍 %s-%s")));
        return locales;
    }
}
