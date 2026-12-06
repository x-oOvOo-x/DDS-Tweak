package ddstweak.core.world.overlay;

//#if MC >= 12111
import fi.dy.masa.malilib.interfaces.IRenderer;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
//#if MC >= 260100
//$$ import com.mojang.blaze3d.pipeline.RenderTarget;
//$$ import net.minecraft.client.renderer.RenderBuffers;
//$$ import net.minecraft.client.renderer.culling.Frustum;
//$$ import net.minecraft.client.renderer.state.level.CameraRenderState;
//$$ import net.minecraft.util.profiling.ProfilerFiller;
//$$ import org.joml.Vector4f;
//#if MC >= 260300
//$$ import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
//#else
//$$ import com.mojang.blaze3d.buffers.GpuBufferSlice;
//$$ import org.joml.Matrix4fc;
//#endif
//#endif

/** Single MaLiLib world-render hook dispatching ordered feature-owned layers. */
public final class WorldOverlayRenderer implements IRenderer {
    public static final WorldOverlayRenderer INSTANCE = new WorldOverlayRenderer();
    private static final Logger LOGGER = LoggerFactory.getLogger(WorldOverlayRenderer.class);

    private WorldOverlayRenderer() {}

    //#if MC >= 260300
    //$$ @Override public void onRenderWorldLast(RenderTarget fb, CameraRenderState cameraState, Frustum culling,
    //$$         RenderBuffers buffers, GpuBufferSlice terrainFog, Vector4f fogColor, ProfilerFiller profiler) { render(); }
    //#elseif MC >= 260100
    //$$ @Override public void onRenderWorldLast(RenderTarget fb, Matrix4fc modelViewMatrix, CameraRenderState cameraState, Frustum culling,
    //$$         RenderBuffers buffers, GpuBufferSlice terrainFog, Vector4f fogColor, ProfilerFiller profiler) { render(); }
    //#else
    @Override public void onRenderWorldLast(Matrix4f posMatrix, Matrix4f projMatrix) { render(); }
    //#endif

    private static void render() {
        for (WorldOverlayLayerRegistry.Registration layer : WorldOverlayManager.layers().orderedLayers()) {
            if (!layer.isActive()) continue;
            try {
                layer.render();
            } catch (RuntimeException error) {
                LOGGER.error("World overlay layer '{}' failed", layer.id(), error);
            }
        }
    }
}
//#endif
