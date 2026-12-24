package ddstweak.core.world.overlay;

//#if MC >= 12111
import fi.dy.masa.malilib.render.MaLiLibPipelines;
import fi.dy.masa.malilib.render.RenderContext;
import fi.dy.masa.malilib.render.RenderUtils;
import fi.dy.masa.malilib.util.data.Color4f;
import net.minecraft.core.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Shared batched translucent block-face and through-wall outline rendering for world overlays.
 * 为世界覆盖层提供批量半透明方块面与穿墙轮廓绘制。
 */
public final class WorldOverlayBlockRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger(WorldOverlayBlockRenderer.class);
    private static boolean reportedRenderError;

    private WorldOverlayBlockRenderer() {}

    public static Batch beginBatch() {
        return new Batch();
    }

    public static void renderBlock(BlockPos pos, Color4f fill, Color4f outline) {
        try (Batch batch = beginBatch()) {
            batch.add(pos, fill, outline);
            batch.draw();
        }
    }

    /** Batch blocks of one color pair through the same shared fill and outline contexts. */
    public static void renderBlocks(List<BlockPos> positions, Color4f fill, Color4f outline) {
        if (positions.isEmpty()) return;
        try (Batch batch = beginBatch()) {
            for (BlockPos pos : positions) batch.add(pos, fill, outline);
            batch.draw();
        }
    }

    private static RenderContext createFillContext() {
        //#if MC >= 260400
        //$$ return new RenderContext(() -> "ddstweak:worldOverlayFill",
        //$$         MaLiLibPipelines.POSITION_COLOR_TRANSLUCENT_NO_DEPTH, 0);
        //#elseif MC >= 260200
        //$$ return new RenderContext(() -> "ddstweak:worldOverlayFill",
        //$$         MaLiLibPipelines.POSITION_COLOR_TRANSLUCENT_NO_DEPTH_NO_CULL, 0);
        //#else
        return new RenderContext(() -> "ddstweak:worldOverlayFill",
                MaLiLibPipelines.POSITION_COLOR_TRANSLUCENT_NO_DEPTH_NO_CULL);
        //#endif
    }

    private static RenderContext createOutlineContext() {
        //#if MC >= 260400
        //$$ return new RenderContext(() -> "ddstweak:worldOverlayOutline",
        //$$         MaLiLibPipelines.DEBUG_LINES_TRANSLUCENT_NO_DEPTH, 0);
        //#elseif MC >= 260200
        //$$ return new RenderContext(() -> "ddstweak:worldOverlayOutline",
        //$$         MaLiLibPipelines.DEBUG_LINES_MASA_SIMPLE_NO_DEPTH_NO_CULL, 0);
        //#else
        return new RenderContext(() -> "ddstweak:worldOverlayOutline",
                MaLiLibPipelines.DEBUG_LINES_MASA_SIMPLE_NO_DEPTH_NO_CULL);
        //#endif
    }

    private static void drawContext(RenderContext context) {
        try {
            context.draw(false);
        } catch (Exception error) {
            reportRenderError(error);
        }
    }

    private static void closeContext(RenderContext context) {
        try {
            context.close();
        } catch (Exception error) {
            reportRenderError(error);
        }
    }

    private static void reportRenderError(Exception error) {
        if (!reportedRenderError) {
            reportedRenderError = true;
            LOGGER.error("Could not render batched world-overlay blocks", error);
        }
    }

    /**
     * Collects every marker's vertices and submits at most one fill draw and one outline draw.
     * Colors are vertex attributes, so different marker states do not need separate contexts.
     */
    public static final class Batch implements AutoCloseable {
        private final RenderContext fillContext;
        private final RenderContext outlineContext;
        private boolean hasFillGeometry;
        private boolean hasOutlineGeometry;
        private boolean drawn;
        private boolean closed;

        private Batch() {
            fillContext = createFillContext();
            RenderContext outline;
            try {
                outline = createOutlineContext();
            } catch (RuntimeException error) {
                closeContext(fillContext);
                throw error;
            }
            outlineContext = outline;
        }

        public void add(BlockPos pos, Color4f fill, Color4f outline) {
            ensureWritable();
            if (fill != null && fill.a > 0) {
                try {
                    RenderUtils.renderAreaSidesBatched(pos, pos, fill, 0.002, fillContext.getBuilder());
                    hasFillGeometry = true;
                } catch (Exception error) {
                    reportRenderError(error);
                }
            }
            if (outline != null && outline.a > 0) {
                try {
                    RenderUtils.drawBlockBoundingBoxOutlinesBatchedLinesSimple(
                            pos, outline, 0.003F, 4.0F, outlineContext.getBuilder());
                    hasOutlineGeometry = true;
                } catch (Exception error) {
                    reportRenderError(error);
                }
            }
        }

        /** Four vertical faces and their outer edges, with no top/bottom fill.
         * 四个垂直侧面及轮廓，不填充顶面和底面。 */
        public void addWalls(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                             Color4f fill, Color4f outline) {
            ensureWritable();
            var camera = RenderUtils.camPos();
            float x1 = (float) (minX - camera.x), y1 = (float) (minY - camera.y), z1 = (float) (minZ - camera.z);
            float x2 = (float) (maxX - camera.x), y2 = (float) (maxY - camera.y), z2 = (float) (maxZ - camera.z);
            if (fill != null && fill.a > 0) {
                RenderUtils.drawBoxHorizontalSidesBatchedQuads(x1, y1, z1, x2, y2, z2, fill, fillContext.getBuilder());
                hasFillGeometry = true;
            }
            if (outline != null && outline.a > 0) {
                RenderUtils.drawBoxAllEdgesBatchedLines(x1, y1, z1, x2, y2, z2, outline, 2.0F, outlineContext.getBuilder());
                hasOutlineGeometry = true;
            }
        }

        /** Six outer faces and configurable outline width; existing wall consumers are unchanged. */
        public void addCuboid(double minX,double minY,double minZ,double maxX,double maxY,double maxZ,
                              Color4f fill,Color4f outline,float lineWidth){
            ensureWritable();
            var camera=RenderUtils.camPos();
            float x1=(float)(minX-camera.x),y1=(float)(minY-camera.y),z1=(float)(minZ-camera.z);
            float x2=(float)(maxX-camera.x),y2=(float)(maxY-camera.y),z2=(float)(maxZ-camera.z);
            if(fill!=null&&fill.a>0){
                RenderUtils.drawBoxAllSidesBatchedQuads(x1,y1,z1,x2,y2,z2,fill,fillContext.getBuilder());
                hasFillGeometry=true;
            }
            if(outline!=null&&outline.a>0){
                RenderUtils.drawBoxAllEdgesBatchedLines(x1,y1,z1,x2,y2,z2,outline,lineWidth,outlineContext.getBuilder());
                hasOutlineGeometry=true;
            }
        }

        public void draw() {
            if (closed) throw new IllegalStateException("World overlay batch is closed");
            if (drawn) return;
            drawn = true;
            if (hasFillGeometry) drawContext(fillContext);
            if (hasOutlineGeometry) drawContext(outlineContext);
        }

        private void ensureWritable() {
            if (closed || drawn) throw new IllegalStateException("World overlay batch is no longer writable");
        }

        @Override
        public void close() {
            if (closed) return;
            closed = true;
            closeContext(outlineContext);
            closeContext(fillContext);
        }
    }
}
//#endif
