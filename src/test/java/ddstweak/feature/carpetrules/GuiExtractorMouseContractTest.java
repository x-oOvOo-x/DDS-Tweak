package ddstweak.feature.carpetrules;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class GuiExtractorMouseContractTest {
    private static String read(String path) throws Exception {
        return Files.readString(Path.of(path));
    }

    @Test void scopedCoordinatesAreRestoredAndVersionGated() throws Exception {
        String compat=read("src/main/java/ddstweak/platform/minecraft/ScreenRenderCompat.java");
        int start=compat.indexOf("public static void withExtractorMouse(");
        int end=compat.indexOf("//#endif",start);
        assertTrue(start>=0 && end>start);
        String method=compat.substring(start,end);
        int x=method.indexOf("ddsTweak$setMouseX(x)");
        int y=method.indexOf("ddsTweak$setMouseY(y)");
        int run=method.indexOf("body.run()");
        int restore=method.indexOf("}finally{");
        assertTrue(x>=0 && x<y && y<run && restore>run);
        assertTrue(method.indexOf("ddsTweak$setMouseX(previousX)")>restore);
        assertTrue(method.indexOf("ddsTweak$setMouseY(previousY)")>restore);
        String build=read("common.gradle");
        assertTrue(build.contains("if (mcVersion < 26_04_00) exclude 'ddstweak/mixin/gui/GuiGraphicsExtractorMouseAccessor.java'"));
        assertTrue(build.contains("if (mcVersion < 26_04_00) unavailable.add('gui.GuiGraphicsExtractorMouseAccessor')"));
    }

    @Test void scaledScreensKeepOldCallbacksAndScopeNewNativeExtraction() throws Exception {
        for(String name:new String[]{"carpetrules/CarpetRuleManagerScreen","carpetrules/CarpetRulePresetScreen",
                "carpetrules/CarpetRuleHistoryScreen","materialsupply/MaterialSupplyManagerScreen",
                "cameraplayerselector/CameraCommandConfigScreen","cameraplayerselector/CameraQuickCommandEditorScreen"}) {
            String screen=read("src/main/java/ddstweak/feature/"+name+".java").replace("\r\n","\n");
            int modern=screen.indexOf("//#if MC >= 260400\n    //$$ @Override public void extract");
            int previous=screen.indexOf("//#elseif MC >= 260100",modern);
            assertTrue(modern>=0 && previous>modern,name);
            String branch=screen.substring(modern,previous);
            assertTrue(branch.contains("withExtractorMouse("),name);
            assertTrue(branch.contains("()->super.extractRenderState("),name);
            assertTrue(branch.contains(".mouseX()") && branch.contains(".mouseY()"),name);
            assertTrue(screen.substring(previous).contains("super.extractRenderState("),name);
        }
    }
}
