package ddstweak.feature.materialsupply;

//#if MC >= 12111
import ddstweak.config.Configs;
import ddstweak.core.world.overlay.WorldOverlayBlockRenderer;
import ddstweak.core.world.overlay.WorldOverlayManager;
import fi.dy.masa.malilib.render.RenderUtils;
//#if MC >= 260400
//$$ import fi.dy.masa.malilib.util.position.Vec3d;
//$$ import fi.dy.masa.malilib.util.text.TextAlignment;
//#endif
import fi.dy.masa.malilib.util.data.Color4f;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/** Client-only world geometry; no block scan, chunk load or inventory access. */
public final class MaterialSupplyRegionRenderer {
    private static final Color4f NO_COLOR=new Color4f(0,0,0,0);
    private static List<MaterialArea> areas=List.of();
    private static ClientLevel level;
    private static Object connection;
    private static boolean initialized;

    private MaterialSupplyRegionRenderer(){}

    public static void initialize(){
        if(initialized)return;
        initialized=true;
        ClientTickEvents.END_CLIENT_TICK.register(MaterialSupplyRegionRenderer::tick);
        WorldOverlayManager.registerLayer("material-supply-regions",30,MaterialSupplyRegionRenderer::render);
    }

    private static void tick(Minecraft mc){
        MaterialSupplyClientAreas.tickSelection(mc);
        level=mc.level;
        connection=mc.getConnection();
        areas=level!=null&&connection!=null&&Configs.Tweaks.MATERIAL_REGIONS_VISIBLE.getBooleanValue()
                ?MaterialSupplyClientAreas.visibleAreas():List.of();
    }

    private static void render(){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||level!=mc.level||connection!=mc.getConnection())return;
        var camera=RenderUtils.camPos();
        var nearby=Configs.Tweaks.MATERIAL_REGIONS_VISIBLE.getBooleanValue()
                ?areas.stream().filter(a->MaterialAreaRenderPolicy.nearby(a,camera.x,camera.y,camera.z,
                MaterialAreaRenderPolicy.OUTLINE_DISTANCE)).toList():List.<MaterialArea>of();
        SelectionPreview preview=MaterialSupplyClientAreas.preview(mc);
        if(nearby.isEmpty()&&preview==null)return;
        List<Frame> frames=new ArrayList<>();
        for(MaterialArea a:nearby){
            int rgb=MaterialAreaRenderPolicy.colorRgb(a.id);
            Color4f color=new Color4f(((rgb>>16)&255)/255F,((rgb>>8)&255)/255F,(rgb&255)/255F,1F);
            frames.add(new Frame(a.minX-0.002,a.minY-0.002,a.minZ-0.002,
                    a.maxX+1.002,a.maxY+1.002,a.maxZ+1.002,color,0.06F,1.0/32));
        }
        if(preview!=null)collectPreview(frames,preview);
        renderLabels(nearby,preview,camera.x,camera.y,camera.z);
        try(WorldOverlayBlockRenderer.Batch batch=WorldOverlayBlockRenderer.beginBatch()){
            // Submit translucent faces before solid edges to keep the frame legible.
            // 先绘制半透明面，再绘制实体边框，避免填充面遮淡轮廓。
            for(Frame f:frames)f.addFill(batch);
            for(Frame f:frames)f.addOutline(batch);
            batch.draw();
        }
    }

    private static void renderLabels(List<MaterialArea> nearby,SelectionPreview preview,
                                     double cameraX,double cameraY,double cameraZ){
        float delta=renderDelta();
        if(preview!=null&&preview.first!=null&&preview.end()!=null){
            var a=preview.first;var b=preview.end();
            double x=(a.getX()+(double)b.getX()+1)*0.5;
            double y=Math.max(a.getY(),b.getY())+1.25;
            double z=(a.getZ()+(double)b.getZ()+1)*0.5;
            renderLabel(preview.size(),x,y,z,delta);
        }
        for(MaterialArea a:nearby){
            double x=(a.minX+(double)a.maxX+1)*0.5;
            double y=a.maxY+1.25;
            double z=(a.minZ+(double)a.maxZ+1)*0.5;
            double dx=x-cameraX,dy=y-cameraY,dz=z-cameraZ;
            if(dx*dx+dy*dy+dz*dz>MaterialAreaRenderPolicy.LABEL_DISTANCE*MaterialAreaRenderPolicy.LABEL_DISTANCE)continue;
            renderLabel(a.name,x,y,z,delta);
        }
    }

    private static void renderLabel(String label,double x,double y,double z,float delta){
        //#if MC >= 260400
        //$$ // Use depth-tested labels for reliable 26.4 world glyph rendering.
        //$$ // 26.4 使用普通深度测试文字，保证字形正常显示。
        //$$ RenderUtils.scheduleTextPlate(List.of(label),new Vec3d(x,y,z),0.025F,false,TextAlignment.CENTER);
        //#else
        RenderUtils.drawTextPlate(List.of(label),x,y,z,0.025F,delta);
        //#endif
    }

    private static float renderDelta(){
        //#if MC >= 260100
        //$$ return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        //#else
        return 1.0F;
        //#endif
    }

    private static void collectPreview(List<Frame> frames,SelectionPreview p){
        var a=p.first;var b=p.end();
        if(a!=null&&b!=null){
            Color4f outline=SelectionPreview.valid(a,b)?new Color4f(1F,0.85F,0.25F,1F):new Color4f(1F,0.2F,0.2F,1F);
            frames.add(new Frame(Math.min(a.getX(),b.getX())-0.003,Math.min(a.getY(),b.getY())-0.003,Math.min(a.getZ(),b.getZ())-0.003,
                    Math.max(a.getX(),b.getX())+1.003,Math.max(a.getY(),b.getY())+1.003,Math.max(a.getZ(),b.getZ())+1.003,
                    outline,0.12F,1.0/16));
        }
        if(a!=null)frames.add(cornerFill(a,new Color4f(1F,0.2F,0.2F,1F)));
        if(p.second!=null)frames.add(cornerFill(p.second,new Color4f(0.2F,0.55F,1F,1F)));
    }

    private static Frame cornerFill(BlockPos pos,Color4f color){
        return new Frame(pos.getX()-0.003,pos.getY()-0.003,pos.getZ()-0.003,
                pos.getX()+1.003,pos.getY()+1.003,pos.getZ()+1.003,color,0.12F,0);
    }

    private record Frame(double minX,double minY,double minZ,double maxX,double maxY,double maxZ,
                         Color4f color,float alpha,double width){
        void addFill(WorldOverlayBlockRenderer.Batch batch){
            if(alpha>0)batch.addCuboid(minX,minY,minZ,maxX,maxY,maxZ,
                    new Color4f(color.r,color.g,color.b,alpha),NO_COLOR,1F);
        }

        void addOutline(WorldOverlayBlockRenderer.Batch batch){
            if(width<=0)return;
            MaterialRegionOutlineGeometry.forEachBar(minX,minY,minZ,maxX,maxY,maxZ,width,
                    (x1,y1,z1,x2,y2,z2)->batch.addCuboid(x1,y1,z1,x2,y2,z2,color,NO_COLOR,1F));
        }
    }
}
//#endif
