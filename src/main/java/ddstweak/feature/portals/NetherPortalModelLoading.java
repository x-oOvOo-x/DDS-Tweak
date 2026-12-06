package ddstweak.feature.portals;

//#if MC >= 12105
import com.mojang.math.Quadrant;
//#else
//$$ import ddstweak.mixin.feature.portals.LegacyPortalBlockModelAccessor;
//$$ import net.minecraft.client.renderer.block.model.BlockFaceUV;
//#endif
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
//#if MC >= 11904
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import org.joml.Vector3fc;
//#else
//$$ import net.minecraft.resources.ResourceLocation;
//$$ import com.mojang.math.Vector3f;
//#endif
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.Direction;

//#if MC >= 260100
//$$ import net.minecraft.client.resources.model.cuboid.CuboidFace;
//$$ import net.minecraft.client.resources.model.cuboid.CuboidModel;
//$$ import net.minecraft.client.resources.model.cuboid.CuboidModelElement;
//$$ import net.minecraft.client.resources.model.cuboid.UnbakedCuboidGeometry;
//#else
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockModel;
//#if MC >= 12105
import net.minecraft.client.renderer.block.model.SimpleUnbakedGeometry;
//#endif
//#endif

/**
 * Extends standard portal slabs at model-load time; preserves custom geometry.
 * 在模型加载阶段补齐标准传送门薄片的外露面。
 */
public final class NetherPortalModelLoading {
    private static final String EAST_WEST_MODEL = "minecraft:block/nether_portal_ew";
    private static final String NORTH_SOUTH_MODEL = "minecraft:block/nether_portal_ns";
    private static final Map<Direction.Axis, Set<Direction>> ADDED = new ConcurrentHashMap<>();

    private NetherPortalModelLoading() {}

    public static void register() {
        //#if MC >= 11904
        ModelLoadingPlugin.register(context -> {
            ADDED.clear();
            // A resource reload uses one configuration snapshot for both portal axes.
            // 一次资源重载对两个传送门轴向使用同一份配置快照。
            boolean enabled = PortalSideRenderingFeature.isNetherPortalSideRenderingEnabled();
            context.modifyModelOnLoad().register((model, modelContext) -> modify(model, modelContext, enabled));
        });
        //#endif
    }

    public static boolean isAddedSide(Direction.Axis portalAxis, Direction face) {
        Set<Direction> faces = ADDED.get(portalAxis);
        return faces != null && faces.contains(face);
    }

    //#if MC >= 11904
    private static UnbakedModel modify(UnbakedModel model, ModelModifier.OnLoad.Context context, boolean enabled) {
        if (!enabled) return model;
        //#if MC >= 12100 && MC < 12104
        //$$ if (context.resourceId() == null) return model;
        //$$ String id = context.resourceId().toString();
        //#else
        String id = context.id().toString();
        //#endif
        if (EAST_WEST_MODEL.equals(id)) return extend(model, Direction.Axis.Z);
        if (NORTH_SOUTH_MODEL.equals(id)) return extend(model, Direction.Axis.X);
        return model;
    }
    //#endif

    //#if MC >= 11404 && MC < 11904
    //$$ public static BlockModel modifyLegacyModel(ResourceLocation id, BlockModel model) {
    //$$     String modelId = id.toString();
    //$$     if (EAST_WEST_MODEL.equals(modelId)) {
    //$$         ADDED.remove(Direction.Axis.Z);
    //$$         return PortalSideRenderingFeature.isNetherPortalSideRenderingEnabled()
    //$$                 ? (BlockModel) extend(model, Direction.Axis.Z) : model;
    //$$     }
    //$$     if (NORTH_SOUTH_MODEL.equals(modelId)) {
    //$$         ADDED.remove(Direction.Axis.X);
    //$$         return PortalSideRenderingFeature.isNetherPortalSideRenderingEnabled()
    //$$                 ? (BlockModel) extend(model, Direction.Axis.X) : model;
    //$$     }
    //$$     return model;
    //$$ }
    //#endif

    private static Direction front(Direction.Axis portalAxis) {
        return portalAxis == Direction.Axis.X ? Direction.NORTH : Direction.EAST;
    }

    //#if MC >= 11904
    static boolean isStandardSlab(Vector3fc from, Vector3fc to, Direction.Axis portalAxis) {
        if (from.y() != 0 || to.y() != 16) return false;
        if (portalAxis == Direction.Axis.X)
            return from.x() == 0 && to.x() == 16 && from.z() > 0
                    && from.z() < to.z() && to.z() < 16;
        if (portalAxis == Direction.Axis.Z)
            return from.z() == 0 && to.z() == 16 && from.x() > 0
                    && from.x() < to.x() && to.x() < 16;
        return false;
    }
    //#else
    //$$ static boolean isStandardSlab(Vector3f from, Vector3f to, Direction.Axis portalAxis) {
    //$$     if (from.y() != 0 || to.y() != 16) return false;
    //$$     if (portalAxis == Direction.Axis.X)
    //$$         return from.x() == 0 && to.x() == 16 && from.z() > 0
    //$$                 && from.z() < to.z() && to.z() < 16;
    //$$     if (portalAxis == Direction.Axis.Z)
    //$$         return from.z() == 0 && to.z() == 16 && from.x() > 0
    //$$                 && from.x() < to.x() && to.x() < 16;
    //$$     return false;
    //$$ }
    //#endif

    static EnumSet<Direction> missingSides(Direction.Axis axis, Set<Direction> present) {
        Direction main = front(axis);
        EnumSet<Direction> missing = EnumSet.allOf(Direction.class);
        missing.remove(main);
        missing.remove(main.getOpposite());
        missing.removeAll(present);
        return missing;
    }

    private static Set<Direction> immutableFaces(EnumSet<Direction> faces) {
        return Collections.unmodifiableSet(EnumSet.copyOf(faces));
    }

    //#if MC >= 260100
    //$$ private static UnbakedModel extend(UnbakedModel model, Direction.Axis axis) {
    //$$     if (!(model instanceof CuboidModel cuboid)
    //$$             || !(cuboid.geometry() instanceof UnbakedCuboidGeometry geometry)
    //$$             || geometry.elements().size() != 1) return model;
    //$$     CuboidModelElement original = geometry.elements().get(0);
    //$$     if (original.rotation() != null || !isStandardSlab(original.from(), original.to(), axis)) return model;
    //$$     CuboidFace template = original.faces().get(front(axis));
    //$$     CuboidFace opposite = original.faces().get(front(axis).getOpposite());
    //$$     if (template == null || opposite == null || !template.texture().equals(opposite.texture())
    //$$             || template.tintIndex() != opposite.tintIndex()) return model;
    //$$     EnumSet<Direction> missing = missingSides(axis, original.faces().keySet());
    //$$     if (missing.isEmpty()) return model;
    //$$     Map<Direction, CuboidFace> faces = new EnumMap<>(Direction.class);
    //$$     faces.putAll(original.faces());
    //$$     for (Direction direction : missing)
    //$$         faces.put(direction, new CuboidFace(direction, template.tintIndex(), template.texture(), null, Quadrant.R0));
    //$$     CuboidModelElement extended = new CuboidModelElement(original.from(), original.to(),
    //$$             faces, original.rotation(),
    //#if MC >= 260300
    //$$             original.shadeDirectionOverride(),
    //#else
    //$$             original.shade(),
    //#endif
    //$$             original.lightEmission());
    //$$     ADDED.put(axis, immutableFaces(missing));
    //$$     return new CuboidModel(new UnbakedCuboidGeometry(List.of(extended)),
    //$$             cuboid.guiLight(), cuboid.ambientOcclusion(), cuboid.transforms(),
    //$$             cuboid.textureSlots(), cuboid.parent());
    //$$ }
    //#elseif MC >= 12105
    private static UnbakedModel extend(UnbakedModel model, Direction.Axis axis) {
        if (!(model instanceof BlockModel blockModel)
                || !(blockModel.geometry() instanceof SimpleUnbakedGeometry geometry)
                || geometry.elements().size() != 1) return model;
        BlockElement original = geometry.elements().get(0);
        if (original.rotation() != null || !isStandardSlab(original.from(), original.to(), axis)) return model;
        BlockElementFace template = original.faces().get(front(axis));
        BlockElementFace opposite = original.faces().get(front(axis).getOpposite());
        if (template == null || opposite == null || !template.texture().equals(opposite.texture())
                || template.tintIndex() != opposite.tintIndex()) return model;
        EnumSet<Direction> missing = missingSides(axis, original.faces().keySet());
        if (missing.isEmpty()) return model;
        Map<Direction, BlockElementFace> faces = new EnumMap<>(Direction.class);
        faces.putAll(original.faces());
        for (Direction direction : missing)
            faces.put(direction, new BlockElementFace(direction, template.tintIndex(), template.texture(), null, Quadrant.R0));
        BlockElement extended = new BlockElement(original.from(), original.to(), faces,
                original.rotation(), original.shade(), original.lightEmission());
        ADDED.put(axis, immutableFaces(missing));
        return new BlockModel(new SimpleUnbakedGeometry(List.of(extended)),
                blockModel.guiLight(), blockModel.ambientOcclusion(), blockModel.transforms(),
                blockModel.textureSlots(), blockModel.parent());
    }
    //#else
    //$$ private static UnbakedModel extend(UnbakedModel model, Direction.Axis axis) {
    //$$     if (!(model instanceof BlockModel)) return model;
    //$$     BlockModel blockModel = (BlockModel) model;
    //$$     LegacyPortalBlockModelAccessor access = (LegacyPortalBlockModelAccessor) blockModel;
    //$$     List<BlockElement> elements = access.ddstweak$getElements();
    //$$     if (elements.size() != 1) return model;
    //$$     BlockElement original = elements.get(0);
    //$$     if (original.rotation != null || !isStandardSlab(original.from, original.to, axis)) return model;
    //$$     BlockElementFace template = original.faces.get(front(axis));
    //$$     BlockElementFace opposite = original.faces.get(front(axis).getOpposite());
    //$$     if (template == null || opposite == null) return model;
    //#if MC >= 12100
    //$$     String texture = template.texture();
    //$$     int tint = template.tintIndex();
    //$$     if (!texture.equals(opposite.texture()) || tint != opposite.tintIndex()) return model;
    //#else
    //$$     String texture = template.texture;
    //$$     int tint = template.tintIndex;
    //$$     if (!texture.equals(opposite.texture) || tint != opposite.tintIndex) return model;
    //#endif
    //$$     EnumSet<Direction> missing = missingSides(axis, original.faces.keySet());
    //$$     if (missing.isEmpty()) return model;
    //$$     Map<Direction, BlockElementFace> faces = new EnumMap<>(Direction.class);
    //$$     faces.putAll(original.faces);
    //$$     for (Direction direction : missing)
    //$$         faces.put(direction, new BlockElementFace(direction, tint, texture, new BlockFaceUV(null, 0)));
    //#if MC >= 12102
    //$$     BlockElement extended = new BlockElement(original.from, original.to, faces, original.rotation, original.shade, original.lightEmission);
    //#else
    //$$     BlockElement extended = new BlockElement(original.from, original.to, faces, original.rotation, original.shade);
    //#endif
    //$$     access.ddstweak$setElements(Collections.singletonList(extended));
    //$$     ADDED.put(axis, immutableFaces(missing));
    //$$     return model;
    //$$ }
    //#endif
}
