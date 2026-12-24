package ddstweak.mixin.feature.materialsupply;

//#if MC >= 12111
import ddstweak.feature.materialsupply.MaterialSupplySelectionInput;
import fi.dy.masa.malilib.event.InputEventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prioritize SMS selection clicks and wheel input without affecting other gameplay input. */
@Mixin(value=InputEventHandler.class,remap=false)
public abstract class SelectionMouseDispatchMixin {
    @Inject(method="onMouseClick",at=@At(value="INVOKE",
            target="Lfi/dy/masa/malilib/event/InputEventHandler;checkKeyBindsForChanges(I)Z",remap=false),
            cancellable=true,require=1,remap=false)
    private void ddstweak$selectionMouse(MouseButtonEvent event,int action,
            //#if MC < 260300
            Minecraft mc,
            //#endif
            CallbackInfoReturnable<Boolean> cir){
        if(MaterialSupplySelectionInput.consumeMouse(event,action==1))cir.setReturnValue(true);
    }

    @Inject(method="onMouseScroll",at=@At("HEAD"),cancellable=true,require=1,remap=false)
    private void ddstweak$selectionScroll(double mouseX,double mouseY,double xOffset,double yOffset,
            //#if MC < 260300
            Minecraft mc,
            //#endif
            CallbackInfoReturnable<Boolean> cir){
        if(MaterialSupplySelectionInput.consumeScroll(yOffset))cir.setReturnValue(true);
    }
}
//#endif
