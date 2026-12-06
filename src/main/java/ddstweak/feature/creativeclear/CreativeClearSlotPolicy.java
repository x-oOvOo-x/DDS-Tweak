package ddstweak.feature.creativeclear;

/** 
 * Fixed vanilla player-menu semantics; only the 36 storage positions are editable.
 * 原版玩家菜单槽位语义固定，仅 36 个普通存储槽可编辑。
 */
public final class CreativeClearSlotPolicy {
    public static final int MENU_SIZE=46;
    private static final long MASK=(1L<<36)-1;

    private CreativeClearSlotPolicy(){}

    public static long sanitize(long mask){return mask&MASK;}

    public static boolean editable(int id){return id>=9&&id<=44;}

    public static boolean protectedSlot(long mask,int id){
        return (id>=5&&id<=8)||customProtected(mask,id);
    }

    public static boolean customProtected(long mask,int id){
        return editable(id)&&(mask&(1L<<(id-9)))!=0;
    }

    public static int[] clearTargets(long mask){
        int[] targets=new int[MENU_SIZE-4-Long.bitCount(sanitize(mask))];
        int index=0;
        for(int id=0;id<MENU_SIZE;id++)
            if(!protectedSlot(mask,id))targets[index++]=id;
        return targets;
    }

    public static long toggle(long mask,int id){
        return editable(id)?sanitize(mask^(1L<<(id-9))):sanitize(mask);
    }

    public static int hotbarMenuSlot(int inventoryIndex){
        return inventoryIndex>=0&&inventoryIndex<9?36+inventoryIndex:-1;
    }
}
