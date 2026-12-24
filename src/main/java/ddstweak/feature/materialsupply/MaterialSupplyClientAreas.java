package ddstweak.feature.materialsupply;

import ddstweak.gui.MouseButtonHint;
import ddstweak.platform.malilib.MalilibCompat;
import ddstweak.platform.minecraft.MinecraftCompat;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.BlockPos;
//#if MC >= 12111
import net.minecraft.network.chat.Component;
//#endif
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/**
 * The native two-corner workflow stores only local geometry, never inventory claims.
 * 备用两点选区只保存本地几何数据，不访问仓库或声称服务端已授权。
 */
public final class MaterialSupplyClientAreas {
    private static Path profile;
    private static Object connection;
    private static MaterialSourceCatalog catalog;
    private static Corner first,second;
    private static Object selectionLevel;
    private static boolean selecting;
    private static String editingArea;
    private static int hintTicks;
    private static double selectionScroll;
    private MaterialSupplyClientAreas(){}

    /**
     * Return a detached snapshot for client UI; no live inventory or server authorization.
     * 向界面提供独立副本，防止绕过落盘流程直接修改配置。
     */
    public static MaterialSourceCatalog snapshot(){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||mc.level==null||mc.player==null||!ensureProfile(mc))return null;
        return MaterialSourceCatalog.fromJson(catalog.toJson());
    }

    /**
     * Persist a validated catalog copy before publishing it to the current profile.
     * 原子保存成功后才替换内存状态；失败时保留原数据。
     */
    public static boolean edit(Consumer<MaterialSourceCatalog> change){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||mc.level==null||mc.player==null||change==null||!ensureProfile(mc))return false;
        try{
            MaterialSourceCatalog next=MaterialSourceCatalog.fromJson(catalog.toJson());
            change.accept(next);
            boolean wireChanged=!MaterialSupplyProfileWire.encode(catalog).fingerprint()
                    .equals(MaterialSupplyProfileWire.encode(next).fingerprint());
            next.save(profile);
            catalog=next;
            if(wireChanged)MaterialSupplyProfileClient.onProfileEdited();
            return true;
        }catch(IllegalArgumentException|IOException error){
            return false;
        }
    }

    /** Read immutable area records on the client tick; never serialize JSON per render frame. */
    static List<MaterialArea> visibleAreas(){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||mc.level==null||mc.player==null||!ensureProfile(mc))return Collections.emptyList();
        String dimension=dimensionId(mc);
        List<MaterialArea> result=new ArrayList<>();
        for(MaterialArea area:catalog.areas())
            if(MaterialAreaRenderPolicy.shouldRender(area,dimension))result.add(area);
        return Collections.unmodifiableList(result);
    }

    public static boolean isSelecting(){return selecting;}
    public static boolean beginSelection(String editId){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||mc.player==null||mc.level==null||!ensureProfile(mc))return false;
        //#if MC >= 12111
        if(MaterialSupplySmsClient.selectionBusy()||mc.options.keyAttack.isDown()||mc.options.keyUse.isDown()){
            info(mc,"selection_busy");return false;
        }
        //#endif
        String dimension=dimensionId(mc);
        if(dimension==null)return false;
        // Returning from a GUI resumes the draft instead of silently replacing it.
        if(selecting&&selectionLevel==mc.level){
            if(editId==null||editId.equals(editingArea))return true;
            info(mc,"selection_active");return false;
        }
        MaterialArea target=null;
        if(editId!=null){
            for(MaterialArea a:catalog.areas())if(a.id.equals(editId)){target=a;break;}
            if(target==null||!dimension.equals(target.dimension))return false;
        }
        clearSelection();
        selectionLevel=mc.level;
        selecting=true;
        editingArea=editId;
        if(target!=null){
            first=new Corner(target.minX,target.minY,target.minZ,dimension);
            second=new Corner(target.maxX,target.maxY,target.maxZ,dimension);
        }
        hintTicks=0;
        return true;
    }

    public static boolean toggleSelection(){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||MinecraftCompat.screen(mc)!=null)return false;
        if(selecting)return confirm();
        beginSelection(null);
        return true;
    }

    static void clearSelection(){
        first=null;second=null;selectionLevel=null;selecting=false;editingArea=null;selectionScroll=0;
    }

    static void tickSelection(Minecraft mc){
        if(mc==null||mc.level==null||mc.player==null||!ensureProfile(mc)
                ||(selectionLevel!=null&&selectionLevel!=mc.level)){
            clearSelection();
            return;
        }
        if(MinecraftCompat.screen(mc)!=null)return;
        if(selecting&&++hintTicks>=10){
            hintTicks=0;
            String key=first==null?"selection_first":second==null?"selection_second":
                    SelectionPreview.valid(first.pos(),second.pos())?"selection_confirm":"selection_invalid";
            info(mc,key);
        }
    }

    static SelectionPreview preview(Minecraft mc){
        if(selectionLevel==null||mc.level!=selectionLevel||mc.getConnection()!=connection)return null;
        BlockPos a=first==null?null:first.pos(),b=second==null?null:second.pos();
        BlockPos candidate=selecting&&MinecraftCompat.screen(mc)==null?cameraTarget(mc):null;
        return new SelectionPreview(a,b,candidate,selecting);
    }

    private static BlockPos cameraTarget(Minecraft mc){
        if(mc==null||mc.level==null||mc.getCameraEntity()==null)return null;
        //#if MC >= 12111
        HitResult hit=fi.dy.masa.malilib.util.game.RayTraceUtils.getRayTraceFromEntity(
                mc.level,mc.getCameraEntity(),net.minecraft.world.level.ClipContext.Fluid.NONE,false,64.0);
        if(!(hit instanceof BlockHitResult)||hit.getType()!=HitResult.Type.BLOCK)return null;
        BlockPos pos=((BlockHitResult)hit).getBlockPos();
        return mc.level.hasChunkAt(pos)?pos:null;
        //#else
        //$$ return mc.hitResult instanceof BlockHitResult&&mc.hitResult.getType()==HitResult.Type.BLOCK
        //$$         ?((BlockHitResult)mc.hitResult).getBlockPos():null;
        //#endif
    }

    public static boolean cancel(){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||!ensureProfile(mc))return false;
        clearSelection();
        return true;
    }

    //#if MC >= 12111
    public static boolean adjustSelection(){
        Minecraft mc=Minecraft.getInstance();
        if(!selectionReady(mc))return false;
        if(first==null||second==null)return fail(mc,"corners_required");
        BlockPos target=cameraTarget(mc);
        if(target==null)return fail(mc,"look_at_block");
        applyAdjustment(SelectionAdjustment.adjust(first.pos(),second.pos(),target));
        return true;
    }

    /** Consume wheel events only in the selection mode; accumulate high-resolution wheel deltas. */
    public static boolean scrollSelection(double amount){
        Minecraft mc=Minecraft.getInstance();
        if(!selectionReady(mc)||!Double.isFinite(amount)||amount==0)return false;
        if(first==null||second==null)return fail(mc,"corners_required");
        if(mc.getCameraEntity()==null)return true;
        if(selectionScroll!=0&&Math.signum(selectionScroll)!=Math.signum(amount))selectionScroll=0;
        selectionScroll+=amount;
        int steps=(int)Math.max(-32,Math.min(32,selectionScroll));
        if(steps==0)return true;
        selectionScroll=selectionScroll%1.0;
        var camera=mc.getCameraEntity();
        double yaw=Math.toRadians(camera.getYRot()),pitch=Math.toRadians(camera.getXRot());
        double horizontal=Math.cos(pitch);
        try{
            applyAdjustment(SelectionAdjustment.move(first.pos(),second.pos(),
                    -Math.sin(yaw)*horizontal,-Math.sin(pitch),Math.cos(yaw)*horizontal,steps));
        }catch(ArithmeticException error){
            info(mc,"selection_move_invalid");
        }
        return true;
    }

    private static boolean selectionReady(Minecraft mc){
        if(!selecting||mc==null||mc.level==null||mc.player==null||MinecraftCompat.screen(mc)!=null)return false;
        if(!ensureProfile(mc)||!selecting||selectionLevel!=mc.level){
            clearSelection();return false;
        }
        return true;
    }

    private static void applyAdjustment(SelectionAdjustment adjustment){
        String dimension=first.dimension;
        BlockPos a=adjustment.first,b=adjustment.second;
        first=new Corner(a.getX(),a.getY(),a.getZ(),dimension);
        second=new Corner(b.getX(),b.getY(),b.getZ(),dimension);
        hintTicks=10;
    }
    //#endif

    public static boolean markFirst(){return capture(true);}
    public static boolean markSecond(){return capture(false);}

    private static boolean capture(boolean isFirst){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||mc.player==null||mc.level==null||MinecraftCompat.screen(mc)!=null)return false;
        if(!ensureProfile(mc))return fail(mc,"unavailable");
        BlockPos pos=cameraTarget(mc);
        if(pos==null)return fail(mc,"look_at_block");
        if(selectionLevel!=null&&selectionLevel!=mc.level)clearSelection();
        selectionLevel=mc.level;
        String dimension=dimensionId(mc);
        if(dimension==null)return fail(mc,"unavailable");
        Corner corner=new Corner(pos.getX(),pos.getY(),pos.getZ(),dimension);
        if(isFirst){
            first=corner;
            if(second!=null&&!second.dimension.equals(dimension))second=null;
        }else{
            if(first==null)return fail(mc,"first_required");
            if(!first.dimension.equals(corner.dimension))return fail(mc,"wrong_dimension");
            second=corner;
        }
        info(mc,isFirst?"first_set":"second_set");
        return true;
    }

    public static boolean confirm(){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||mc.player==null||mc.level==null||MinecraftCompat.screen(mc)!=null)return false;
        if(!ensureProfile(mc))return fail(mc,"unavailable");
        if(first==null||second==null)return fail(mc,"corners_required");
        String dimension=dimensionId(mc);
        if(selectionLevel!=mc.level||!first.dimension.equals(dimension)){
            clearSelection();return fail(mc,"wrong_dimension");
        }
        if(!SelectionPreview.valid(first.pos(),second.pos()))return fail(mc,"selection_invalid");
        boolean saved;
        if(editingArea==null){
            saved=saveArea(mc,first.dimension,first.x,first.y,first.z,second.x,second.y,second.z);
        }else{
            final String id=editingArea;
            saved=edit(c->{
                for(MaterialArea a:c.areas())if(a.id.equals(id)&&a.dimension.equals(dimension)){
                    c.putArea(a.withBounds(first.x,first.y,first.z,second.x,second.y,second.z));
                    return;
                }
                throw new IllegalArgumentException("Unknown region");
            });
        }
        if(!saved)return fail(mc,"save_failed");
        clearSelection();
        info(mc,"saved");
        return true;
    }

    /**
     * Toggle a typed 1x1x1 binding for the currently aimed chest/barrel/shulker box.
     * Uses only client block-entity identity, never reads a source inventory.
     * 在管理界面添加准星所指的箱子/木桶/潜影盒；仅保存几何，不读取库存。
     */
    public static boolean addContainerHotkey(){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||mc.player==null||mc.level==null||MinecraftCompat.screen(mc)!=null)return false;
        if(selecting){info(mc,"selection_active");return true;}
        info(mc,addLookedAtContainer());
        return true;
    }

    public static String addLookedAtContainer(){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||mc.player==null||mc.level==null||!ensureProfile(mc))
            return "unavailable";
        BlockPos pos=cameraTarget(mc);
        if(pos==null)return "look_at_container";
        if(selecting)return "selection_active";
        BlockEntity entity=mc.level.getBlockEntity(pos);
        if(!(entity instanceof ChestBlockEntity||entity instanceof BarrelBlockEntity||entity instanceof ShulkerBoxBlockEntity))
            return "look_at_container";
        String dimension=dimensionId(mc);
        if(dimension==null)return "unavailable";
        int x=pos.getX(),y=pos.getY(),z=pos.getZ();
        List<String> bound=catalog.containerBindingsAt(dimension,x,y,z);
        if(!bound.isEmpty())return edit(c->bound.forEach(c::removeArea))?"container_unbound":"save_failed";
        if(catalog.hasLegacySingleBlockAt(dimension,x,y,z))return "container_legacy";
        try{
            String name=MinecraftCompat.translatable(
                    "dds-tweak.material_supply.default_area_name",catalog.areas().size()+1).getString();
            return saveAreas(Collections.singletonList(MaterialArea.createContainer(name,dimension,x,y,z)))
                    ?"container_bound":"save_failed";
        }catch(IllegalArgumentException error){
            return "save_failed";
        }
    }

    private static boolean saveArea(Minecraft mc,String dimension,
                                    int x1,int y1,int z1,int x2,int y2,int z2){
        try{
            String name=MinecraftCompat.translatable(
                    "dds-tweak.material_supply.default_area_name",catalog.areas().size()+1).getString();
            return saveAreas(Collections.singletonList(MaterialArea.create(
                    name,dimension,x1,y1,z1,x2,y2,z2)));
        }catch(IllegalArgumentException error){
            return false;
        }
    }

    /** Atomically persist new enabled regions without implicit group assignment. */
    private static boolean saveAreas(List<MaterialArea> added){
        try{
            MaterialSourceCatalog next=MaterialSourceCatalog.fromJson(catalog.toJson());
            for(MaterialArea area:added)next.putArea(area);
            next.save(profile);
            catalog=next;
            MaterialSupplyProfileClient.onProfileEdited();
            return true;
        }catch(IllegalArgumentException|IOException error){
            return false;
        }
    }

    /** Use the mapped dimension identifier on each Minecraft API generation. */
    // 按游戏版本获取维度注册标识，旧版本不能直接调用新方法。
    private static String dimensionId(Minecraft mc){
        //#if MC >= 12111
        return mc.level.dimension().identifier().toString();
        //#elseif MC >= 11600
        //$$ return mc.level.dimension().location().toString();
        //#else
        //$$ return null;
        //#endif
    }

    private static boolean ensureProfile(Minecraft mc){
        UUID playerId=MinecraftCompat.userProfileId(mc);
        String server=mc.getCurrentServer()!=null?mc.getCurrentServer().ip:null;
        if(server==null){
            String world=MinecraftCompat.singleplayerWorldKey(mc);
            if(world!=null)server="singleplayer:"+world;
        }
        Object currentConnection=mc.getConnection();
        if(playerId==null||server==null||server.trim().isEmpty()||currentConnection==null){
            clear();
            return false;
        }
        String key=UUID.nameUUIDFromBytes(server.getBytes(StandardCharsets.UTF_8)).toString();
        Path target=MalilibCompat.configDirectory().resolve("dds-tweak").resolve("material-supply")
                .resolve(key).resolve(playerId.toString()+".json");
        // A reconnect to the same address is a new session: discard its old corners.
        // 同地址重连也清理未确认的选区，不能跨会话复用临时状态。
        if(!target.equals(profile)||connection!=currentConnection){
            profile=target;connection=currentConnection;catalog=null;clearSelection();
        }
        if(catalog!=null)return true;
        try{catalog=MaterialSourceCatalog.load(profile);return true;}
        catch(IOException ex){return false;}
    }
    private static void clear(){profile=null;connection=null;catalog=null;clearSelection();}
    private static boolean fail(Minecraft mc,String key){
        info(mc,key);
        return true;
    }
    private static void info(Minecraft mc,String key){
        String translation = "dds-tweak.material_supply.status." + key;
        //#if MC >= 12111
        Component message = switch (key) {
            case "selection_first" -> Component.translatable(translation, MouseButtonHint.LEFT.icon());
            case "selection_second" -> Component.translatable(translation, MouseButtonHint.LEFT.icon(), MouseButtonHint.RIGHT.icon());
            case "selection_confirm" -> Component.translatable(translation, MouseButtonHint.MIDDLE.icon());
            case "selection_invalid" -> Component.translatable(translation,
                    MouseButtonHint.LEFT.icon(), MouseButtonHint.RIGHT.icon(), MouseButtonHint.MIDDLE.icon());
            default -> Component.translatable(translation);
        };
        MinecraftCompat.overlayMessage(mc, message);
        //#else
        //$$ MinecraftCompat.overlayMessage(mc, MinecraftCompat.translatable(translation, "", "", ""));
        //#endif
    }

    private static final class Corner {
        final int x,y,z;
        final String dimension;
        BlockPos pos(){return new BlockPos(x,y,z);}
        Corner(int x,int y,int z,String dimension){
            this.x=x;this.y=y;this.z=z;this.dimension=dimension;
        }
    }
}
