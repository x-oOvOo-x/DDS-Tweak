package ddstweak.feature.materialsupply;

//#if MC >= 12111
import ddstweak.platform.minecraft.MinecraftCompat;
import fi.dy.masa.malilib.event.InputEventHandler;
import fi.dy.masa.malilib.hotkeys.IMouseInputHandler;
import fi.dy.masa.malilib.hotkeys.IKeyboardInputHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
//#if MC >= 260300
//$$ import com.mojang.blaze3d.platform.InputConstants;
//#endif

/** Capture selection input without changing the free-camera mod's settings. */
public final class MaterialSupplySelectionInput implements IMouseInputHandler,IKeyboardInputHandler {
    private static final MaterialSupplySelectionInput INSTANCE=new MaterialSupplySelectionInput();
    private boolean capturedLeft,capturedRight,capturedMiddle;
    private MaterialSupplySelectionInput(){}
    public static void initialize(){
        InputEventHandler.getInputManager().registerMouseInputHandler(INSTANCE);
        InputEventHandler.getInputManager().registerKeyboardInputHandler(INSTANCE);
    }
    public static boolean consumeMouse(MouseButtonEvent event,boolean pressed){
        return INSTANCE.onMouseClick(event,pressed);
    }
    @Override public boolean onMouseClick(MouseButtonEvent event,boolean pressed){
        //#if MC >= 260300
        //$$ boolean left=event.button()==InputConstants.MOUSE_BUTTON_LEFT,right=event.button()==InputConstants.MOUSE_BUTTON_RIGHT,
        //$$         middle=event.button()==InputConstants.MOUSE_BUTTON_MIDDLE;
        //#else
        boolean left=event.button()==0,right=event.button()==1,middle=event.button()==2;
        //#endif
        if(!left&&!right&&!middle)return false;
        if(!pressed){
            boolean captured=left?capturedLeft:right?capturedRight:capturedMiddle;
            if(left)capturedLeft=false;else if(right)capturedRight=false;else capturedMiddle=false;
            return captured;
        }
        if(!MaterialSupplyClientAreas.isSelecting()||MinecraftCompat.screen(Minecraft.getInstance())!=null)return false;
        if(left){capturedLeft=true;MaterialSupplyClientAreas.markFirst();}
        else if(right){capturedRight=true;MaterialSupplyClientAreas.markSecond();}
        else{capturedMiddle=true;MaterialSupplyClientAreas.adjustSelection();}
        return true;
    }
    public static boolean consumeScroll(double yOffset){
        Minecraft mc=Minecraft.getInstance();
        if(mc==null||!MaterialSupplyClientAreas.isSelecting()||MinecraftCompat.screen(mc)!=null||yOffset==0)return false;
        double amount=(mc.options.discreteMouseScroll().get()?Math.signum(yOffset):yOffset)
                *mc.options.mouseWheelSensitivity().get();
        if(amount==0)return true;
        return MaterialSupplyClientAreas.scrollSelection(amount);
    }

    @Override public boolean onKeyInput(KeyEvent event,boolean pressed){
        if(pressed&&MaterialSupplyClientAreas.isSelecting()
                &&MinecraftCompat.screen(Minecraft.getInstance())==null){
            if(event.isEscape()){MaterialSupplyClientAreas.cancel();return true;}
            if(event.isConfirmation()){MaterialSupplyClientAreas.confirm();return true;}
        }
        return false;
    }
}
//#endif
