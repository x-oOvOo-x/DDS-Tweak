package ddstweak.feature.creativeclear;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import ddstweak.config.Configs;
import ddstweak.integration.dds.qca.DdsQcaClientNetwork;
import ddstweak.mixin.integration.dds.qca.CreativeSlotWrapperAccessor;
//#if MC < 11700
//$$ import ddstweak.mixin.integration.dds.qca.SlotContainerIndexAccessor;
//#endif
import ddstweak.mixin.fakeplayer.AbstractContainerScreenAccessor;
import ddstweak.platform.minecraft.MinecraftCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Local persistent protection and screen-scoped editing.
 * 本地持久化槽位保护及当前界面编辑状态。
 */
public final class CreativeClearProtection {
    private static final String STATE_KEY="creativeClearProtectedSlots";
    private static long mask;
    private static CreativeModeInventoryScreen editing;
    private static CreativeModeInventoryScreen noticeScreen;
    private static String notice;
    private static long noticeUntil;

    private CreativeClearProtection(){}

    public static void loadState(JsonObject root){
        mask=0;
        JsonElement value=root.get(STATE_KEY);
        if(value!=null&&value.isJsonPrimitive()&&value.getAsJsonPrimitive().isNumber()){
            try{mask=CreativeClearSlotPolicy.sanitize(value.getAsLong());}
            catch(NumberFormatException ignored){}
        }
        editing=null;
        noticeScreen=null;
        notice=null;
    }

    public static void saveState(JsonObject root){root.addProperty(STATE_KEY,mask);}
    public static boolean enabled(){return Configs.Tweaks.CREATIVE_CLEAR_SLOT_PROTECTION.getBooleanValue();}

    private static boolean inventoryTab(CreativeModeInventoryScreen screen){
        //#if MC >= 11904
        return screen.isInventoryOpen();
        //#else
        //$$ for(Slot slot:screen.getMenu().slots)if(slot instanceof CreativeSlotWrapperAccessor)return true;
        //$$ return false;
        //#endif
    }

    private static boolean current(CreativeModeInventoryScreen screen){
        Minecraft mc=Minecraft.getInstance();
        return enabled()&&mc.player!=null&&mc.player.isCreative()&&MinecraftCompat.screen(mc)==screen;
    }

    public static boolean isEditing(CreativeModeInventoryScreen screen){
        if(editing==screen&&(!current(screen)||!inventoryTab(screen)))editing=null;
        return editing==screen;
    }

    public static boolean toggleEditing(){
        Minecraft mc=Minecraft.getInstance();
        if(!(MinecraftCompat.screen(mc) instanceof CreativeModeInventoryScreen))return false;
        CreativeModeInventoryScreen screen=(CreativeModeInventoryScreen)MinecraftCompat.screen(mc);
        if(isEditing(screen)){finishEditing(screen,true);return true;}
        if(!current(screen)||!inventoryTab(screen))return false;
        if(!MinecraftCompat.carried(screen.getMenu(),mc.player).isEmpty()
                ||DdsQcaClientNetwork.creativeStoragePending(screen.getMenu())
                ||!validatedLayout(screen,mc.player)){
            feedback(screen,"rejected");return true;
        }
        editing=screen;
        noticeScreen=null;notice=null;
        return true;
    }

    public static void finishEditing(CreativeModeInventoryScreen screen,boolean notify){
        boolean wasEditing=editing==screen;
        if(wasEditing)editing=null;
        if(noticeScreen==screen){noticeScreen=null;notice=null;}
        if(wasEditing&&notify)feedback(screen,"done");
    }

    public static boolean editClick(CreativeModeInventoryScreen screen,double mouseX,double mouseY,boolean left){
        if(!isEditing(screen))return false;
        AbstractContainerScreenAccessor position=(AbstractContainerScreenAccessor)(Object)screen;
        double x=mouseX-position.ddstweak$clearLeftPos(),y=mouseY-position.ddstweak$clearTopPos();
        for(Slot slot:screen.getMenu().slots){
            if(x<slot.x||x>=slot.x+16||y<slot.y||y>=slot.y+16)continue;
            int id=menuSlot(screen,slot);
            if(left&&CreativeClearSlotPolicy.editable(id)){
                mask=CreativeClearSlotPolicy.toggle(mask,id);
                new Configs().save();
            }
            return true;
        }
        return false;
    }

    public static boolean marker(CreativeModeInventoryScreen screen,Slot slot){
        return current(screen)&&CreativeClearSlotPolicy.customProtected(mask,menuSlot(screen,slot));
    }

    private static int menuSlot(CreativeModeInventoryScreen screen,Slot slot){
        LocalPlayer player=Minecraft.getInstance().player;
        if(player==null||slot==null)return -1;
        if(slot instanceof CreativeSlotWrapperAccessor){
            Slot target=((CreativeSlotWrapperAccessor)slot).ddsTweak$getTarget();
            return player.inventoryMenu.slots.indexOf(target);
        }
        if(!inventoryTab(screen)&&slot.container==MinecraftCompat.playerInventory(player)){
            //#if MC >= 11700
            int index=slot.getContainerSlot();
            //#else
            //$$ int index=((SlotContainerIndexAccessor)(Object)slot).ddsTweak$getContainerSlot();
            //#endif
            return CreativeClearSlotPolicy.hotbarMenuSlot(index);
        }
        return -1;
    }

    private static boolean validatedLayout(CreativeModeInventoryScreen screen,LocalPlayer player){
        AbstractContainerMenu nativeMenu=player.inventoryMenu;
        if(nativeMenu.slots.size()!=CreativeClearSlotPolicy.MENU_SIZE)return false;
        long seen=0;
        for(Slot slot:screen.getMenu().slots){
            if(!(slot instanceof CreativeSlotWrapperAccessor))continue;
            int index=nativeMenu.slots.indexOf(((CreativeSlotWrapperAccessor)slot).ddsTweak$getTarget());
            if(index<0||index>=CreativeClearSlotPolicy.MENU_SIZE||(seen&(1L<<index))!=0)return false;
            seen|=1L<<index;
        }
        // All armor, storage and offhand slots must resolve to unique backing slots.
        // 盔甲、普通存储和副手必须唯一映射到真实槽位。
        long required=((1L<<46)-1)&~((1L<<5)-1);
        return (seen&required)==required;
    }

    /**
     * Use the vanilla creative update for each non-protected slot.
     * 对每个未保护槽位调用原版创造模式更新。
     */
    public static void clear(CreativeModeInventoryScreen screen){
        Minecraft mc=Minecraft.getInstance();
        if(!current(screen)||!inventoryTab(screen)||mc.gameMode==null||mc.getConnection()==null
                ||!validatedLayout(screen,mc.player)||DdsQcaClientNetwork.creativeStoragePending(screen.getMenu())){
            feedback(screen,"rejected");return;
        }
        AbstractContainerMenu nativeMenu=mc.player.inventoryMenu;
        // Match the native destroy loop: update the real local slot, then send its creative update.
        // 沿用原版销毁顺序：先修改真实本地槽位，再发送创造模式槽位更新。
        for(int id:CreativeClearSlotPolicy.clearTargets(mask)){
            nativeMenu.getSlot(id).set(ItemStack.EMPTY);
            mc.gameMode.handleCreativeModeItemAdd(ItemStack.EMPTY,id);
        }
    }

    public static String status(CreativeModeInventoryScreen screen){
        if(!current(screen))return null;
        if(isEditing(screen))return "editing";
        if(noticeScreen!=screen)return null;
        if(System.nanoTime()<noticeUntil)return notice;
        noticeScreen=null;notice=null;
        return null;
    }

    private static void feedback(CreativeModeInventoryScreen screen,String key){
        noticeScreen=screen;notice=key;
        noticeUntil=System.nanoTime()+3_000_000_000L;
    }
}
