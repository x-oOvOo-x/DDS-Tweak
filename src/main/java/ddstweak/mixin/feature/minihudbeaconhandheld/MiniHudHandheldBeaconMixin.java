package ddstweak.mixin.feature.minihudbeaconhandheld;

//#if MC >= 11802
import ddstweak.feature.minihudbeacon.MiniHudBeaconCompat;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

//#if MC >= 12101
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#endif

/**
 * Preserve MiniHUD's native handheld beacon renderer. In 1.18.2-1.20.6
 * the entity is a render argument; in 1.21.1+ it is an update argument.
 */
@Pseudo
//#if MC >= 12101
@Mixin(targets = "fi.dy.masa.minihud.renderer.OverlayRendererHandheldBeaconRange", remap = false)
//#else
//$$ @Mixin(targets = "fi.dy.masa.minihud.renderer.OverlayRenderer", remap = false)
//#endif
public abstract class MiniHudHandheldBeaconMixin {
    //#if MC >= 12101
    @Shadow private int level;
    @Shadow private AABB box;

    @ModifyVariable(method = "update", at = @At("HEAD"),
            argsOnly = true, ordinal = 0, remap = false, require = 0)
    private Entity ddstweak$previewTruePlayer(Entity entity) {
        return MiniHudBeaconCompat.handheldAnchor(entity);
    }

    @Inject(method = "calculateBeaconBoxForPlayer", at = @At("TAIL"),
            remap = false, require = 0)
    private void ddstweak$chunkBounds(Level world, Entity entity, Minecraft mc, CallbackInfo ci) {
        AABB custom = MiniHudBeaconCompat.handheldBox(world, entity, this.level, mc);
        if (custom != null) this.box = custom;
    }
    //#else
    //$$ // Legacy MiniHUD uses the camera entity for renderBeaconBoxForPlayer.
    //$$ // Replace only that argument; keep vanilla geometry unless CDA overrides it.
    //$$ @ModifyVariable(method = "renderBeaconBoxForPlayer", at = @At("HEAD"),
    //$$         argsOnly = true, ordinal = 0, remap = false, require = 1)
    //$$ private static Entity ddstweak$previewTruePlayer(Entity entity) {
    //$$     return MiniHudBeaconCompat.handheldAnchor(entity);
    //$$ }
    //#endif
}
//#endif
