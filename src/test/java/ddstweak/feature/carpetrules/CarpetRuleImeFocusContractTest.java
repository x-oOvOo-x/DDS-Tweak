package ddstweak.feature.carpetrules;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Source-level guard for focus ordering; the real IME behavior still needs a client test.
 * 焦点顺序源码回归检查；输入法是否生效仍需客户端实测。
 */
final class CarpetRuleImeFocusContractTest {
    private static String source(String name) throws Exception {
        return Files.readString(Path.of(
                "src/main/java/ddstweak/feature/carpetrules/" + name + ".java"));
    }

    private static void assertVisibleBeforeFocus(String code,String visible,String focused){
        int shown=code.indexOf(visible);
        assertTrue(shown>=0,"Expected input field to be revealed before focus");
        int focus=code.indexOf(focused,shown);
        assertTrue(focus>shown&&focus-shown<300,
                "Input field must be visible when focus is requested");
    }

    @Test void ruleAndHistorySearchShowTheirFieldsBeforeFocusing() throws Exception {
        String rules=source("CarpetRuleManagerScreen");
        String toggle=rules.substring(rules.indexOf("    void toggleSearch(){"),
                rules.indexOf("    private void nextManager()"));
        assertVisibleBeforeFocus(toggle,"MinecraftCompat.setWidgetVisible(searchBox,true);","setFocused(searchBox);");
        String history=source("CarpetRuleHistoryScreen");
        String click=history.substring(history.indexOf("    private boolean select("));
        assertVisibleBeforeFocus(click,"MinecraftCompat.setWidgetVisible(searchBox,true);","setFocused(searchBox);");
    }

    @Test void editorsReleaseFocusWhenHiddenByAnotherPanel() throws Exception {
        for(String name:new String[]{"CarpetRuleManagerScreen","CarpetRulePresetScreen"}){
            String code=source(name);
            assertTrue(code.contains("if(!visible&&getFocused()==box)setFocused(null);"),name);
        }
        String history=source("CarpetRuleHistoryScreen");
        assertTrue(history.contains("if(!visible&&getFocused()==searchBox)setFocused(null);"));
    }

    @Test void inlineNumberEditorBecomesVisibleBeforeFocus() throws Exception {
        String code=source("CarpetRuleManagerScreen");
        String begin=code.substring(code.indexOf("    void beginInlineNumber("),
                code.indexOf("    /** Enter sends one temporary command"));
        assertTrue(begin.indexOf("positionInlineNumber(visible());")
                < begin.indexOf("setFocused(inlineNumberBox);"));
        assertTrue(begin.contains("if(MinecraftCompat.isWidgetVisible(inlineNumberBox))setFocused(inlineNumberBox);"));
        String positioning=code.substring(code.indexOf("    void positionInlineNumber("),
                code.indexOf("    boolean isChoiceRule("));
        assertTrue(positioning.contains("setInlineNumberVisible(true);"));
        assertTrue(positioning.contains("setInlineNumberVisible(false);"));
    }

    @Test void presetNameAndImportEditorsBecomeVisibleBeforeFocus() throws Exception {
        String code=source("CarpetRulePresetScreen");
        assertVisibleBeforeFocus(code.substring(code.indexOf("    private void createOrSave()")),
                "MinecraftCompat.setWidgetVisible(nameBox,true);","setFocused(nameBox);");
        String init=code.substring(code.indexOf("    @Override protected void init()"),
                code.indexOf("    private Button button("));
        assertVisibleBeforeFocus(init,"setInputVisible(importPathBox,focusImport);",
                "setFocused(focusImport?importPathBox:null);");
        String importing=code.substring(code.indexOf("    private void importPresets()"),
                code.indexOf("    /** Native system chooser"));
        assertVisibleBeforeFocus(importing,"setInputVisible(importPathBox,focusImport);",
                "setFocused(focusImport?importPathBox:null);");
    }
}
