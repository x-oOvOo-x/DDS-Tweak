package ddstweak.mixin.feature.silentautoeat;

//#if MC >= 260400
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//$$ import ddstweak.feature.silentautoeat.SilentAutoEat;
//$$ import ddstweak.feature.silentautoeat.SilentAutoEatPresentation;
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.gui.GuiGraphicsExtractor;
//$$ import net.minecraft.client.gui.screens.inventory.InventoryScreen;
//$$ import net.minecraft.client.player.LocalPlayer;
//$$ import net.minecraft.world.entity.Entity;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;

//$$ @Mixin(InventoryScreen.class)
//$$ public abstract class InventoryPortraitScopeMixin {
//$$     @WrapOperation(method="extractBackground",at=@At(value="INVOKE",
//$$             target="Lnet/minecraft/client/gui/screens/social/EntityPortraitWidget;extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIFFLnet/minecraft/world/entity/Entity;)V"),require=1)
//$$     private void ddstweak$inventoryPortrait(GuiGraphicsExtractor graphics,int x0,int y0,int x1,int y1,
//$$             float scale,float offset,Entity entity,Operation<Void> original){
//$$         LocalPlayer player=Minecraft.getInstance().player;
//$$         if(player==null||entity!=player||!SilentAutoEat.isPresentationActive(player)){
//$$             original.call(graphics,x0,y0,x1,y1,scale,offset,entity);
//$$             return;
//$$         }
//$$         SilentAutoEatPresentation.withInventoryPortrait(player,
//$$                 ()->original.call(graphics,x0,y0,x1,y1,scale,offset,entity));
//$$     }
//$$ }
//#endif
