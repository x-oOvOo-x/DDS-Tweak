package ddstweak.feature.silentautoeat;

/**
 * Single-use authorization for one synchronous Auto Eat inventory click.
 * 自动进食单次同步点击的精确授权，不允许同一授权重复使用。
 */
final class AutoEatClickPermit {
    private final Object player,action;
    private final int menuId,slot,button;
    private boolean used;

    AutoEatClickPermit(Object player,int menuId,int slot,int button,Object action){
        this.player=player;
        this.menuId=menuId;
        this.slot=slot;
        this.button=button;
        this.action=action;
    }

    boolean consume(Object player,int menuId,int slot,int button,Object action){
        if(used||this.player!=player||this.menuId!=menuId||this.slot!=slot
                ||this.button!=button||this.action!=action)return false;
        used=true;
        return true;
    }
}
