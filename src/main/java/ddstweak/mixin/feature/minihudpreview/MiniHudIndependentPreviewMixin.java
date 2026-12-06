package ddstweak.mixin.feature.minihudpreview;

import ddstweak.feature.minihudpreview.MiniHudIndependentPreview;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#if MC >= 12111
import fi.dy.masa.malilib.render.GuiContext;
//#else
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.gui.GuiGraphics;
//#endif
//#if MC >= 12103
import net.minecraft.util.profiling.ProfilerFiller;
//#endif

/**
 * Adds only MiniHUD's missing preview pass after its global-off early return.
 * 只补足总渲染关闭时的预览调用，不改动原有 HUD 与世界覆盖层。
 */
@Pseudo
@Mixin(targets = "fi.dy.masa.minihud.event.RenderHandler", remap = false)
public abstract class MiniHudIndependentPreviewMixin {
    //#if MC >= 260100
    //$$ @Inject(method = "onExtractGuiOverlayPost", at = @At("RETURN"), require = 0, remap = false)
    //$$ private void ddstweak$preview(GuiContext context, float ticks, ProfilerFiller profiler, CallbackInfo ci) {
    //$$     MiniHudIndependentPreview.render(context, profiler, null);
    //$$ }
    //#elseif MC >= 12111
    @Inject(method = "onRenderGameOverlayPostAdvanced", at = @At("RETURN"), require = 0, remap = false)
    private void ddstweak$preview(GuiContext context, float ticks, ProfilerFiller profiler, CallbackInfo ci) {
        MiniHudIndependentPreview.render(context, profiler, null);
    }
    //#elseif MC >= 12103
    //$$ @Inject(method = "onRenderGameOverlayPostAdvanced", at = @At("RETURN"), require = 0, remap = false)
    //$$ private void ddstweak$preview(GuiGraphics graphics, float ticks, ProfilerFiller profiler,
    //$$                                Minecraft minecraft, CallbackInfo ci) {
    //$$     MiniHudIndependentPreview.render(graphics, profiler, minecraft);
    //$$ }
    //#else
    //$$ @Inject(method = "onRenderGameOverlayPost", at = @At("RETURN"), require = 0, remap = false)
    //$$ private void ddstweak$preview(GuiGraphics graphics, CallbackInfo ci) {
    //$$     Minecraft minecraft = Minecraft.getInstance();
    //$$     MiniHudIndependentPreview.render(graphics, minecraft.getProfiler(), minecraft);
    //$$ }
    //#endif
}
