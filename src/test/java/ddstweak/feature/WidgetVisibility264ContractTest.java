package ddstweak.feature;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class WidgetVisibility264ContractTest {
    @Test void compatibilityLayerPreservesVisibilityAndAssignedValue() throws Exception {
        String source=Files.readString(Path.of("src/main/java/ddstweak/platform/minecraft/MinecraftCompat.java"))
                .replace("\r\n","\n");
        int start=source.indexOf("public static boolean setWidgetVisible(");
        int end=source.indexOf("public static Screen screen(",start);
        assertTrue(start>=0&&end>start);
        String methods=source.substring(start,end);
        assertTrue(methods.contains("//#if MC >= 260400\n        //$$ widget.setVisible(visible);\n        //#else\n        widget.visible=visible;"));
        assertTrue(methods.contains("return visible;"));
        assertTrue(methods.contains("//#if MC >= 260400\n        //$$ return widget.isVisible();\n        //#else\n        return widget.visible;"));
    }
}
