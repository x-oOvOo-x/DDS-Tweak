package ddstweak.feature;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SdfGuiPipeline264ContractTest {
    private static String read(String path) throws Exception {
        return Files.readString(Path.of(path));
    }

    @Test void guiPipelineIsVersionSpecificAndUsesExistingShaderContract() throws Exception {
        String source=read("src/main/java/ddstweak/gui/SdfRoundedRectRenderer.java");
        assertTrue(source.contains("import com.mojang.blaze3d.pipeline.RenderPipeline;"));
        assertTrue(source.contains("import com.mojang.blaze3d.vertex.VertexFormat;"));
        assertTrue(source.contains("GuiPipeline.of(() -> RenderPipeline.builder()"));
        assertTrue(source.contains("RenderPipelines.register(RenderPipeline.builder()"));
        assertTrue(source.contains("@Override public GuiPipeline pipeline() { return PIPELINE; }"));
        assertTrue(source.contains("@Override public RenderPipeline pipeline() { return PIPELINE; }"));
        assertTrue(source.contains(".setUv1(radius, mode).setUv3(hx, hy)"));
        assertTrue(source.contains("ColorTargetState(BlendFunction.TRANSLUCENT)"));
    }

    @Test void extractionKeepsNativeClipAndExcludesNewAccessorFromOldJars() throws Exception {
        String source=read("src/main/java/ddstweak/gui/SdfRoundedRectRenderer.java");
        assertTrue(source.contains("access.ddsTweak$getGuiRenderState().addGuiElement(new SdfRect("));
        assertTrue(source.contains("new Matrix3x2f(gui.pose()), access.ddsTweak$getScissorStack().peek()"));
        assertTrue(source.contains("scissor == null ? area : scissor.intersection(area)"));
        String accessor=read("src/main/java/ddstweak/mixin/gui/GuiGraphicsExtractorStateAccessor.java");
        assertTrue(accessor.contains("@Accessor(\"guiRenderState\") GuiRenderState"));
        assertTrue(accessor.contains("@Accessor(\"scissorStack\") GuiGraphicsExtractor.ScissorStack"));
        String build=read("common.gradle");
        assertTrue(build.contains("if (mcVersion < 26_04_00) exclude 'ddstweak/mixin/gui/GuiGraphicsExtractorStateAccessor.java'"));
        assertTrue(build.contains("if (mcVersion < 26_04_00) unavailable.add('gui.GuiGraphicsExtractorStateAccessor')"));
        assertTrue(build.contains("generatedMixins.client.contains('gui.GuiGraphicsExtractorStateAccessor') != (mcVersion >= 26_04_00)"));
    }
}
