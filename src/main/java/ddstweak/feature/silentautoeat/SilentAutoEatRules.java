package ddstweak.feature.silentautoeat;

import java.util.function.IntPredicate;

/**
 * Evaluates food selection and transaction safety conditions.
 * 判断自动进食的食物选择及事务安全条件。
 */
final class SilentAutoEatRules {
    private SilentAutoEatRules(){}

    /** Legacy ordering: inventory before the remaining hotbar. */
    static int selectFoodSource(int selected,IntPredicate eligible){
        return selectFoodSource(selected,eligible,false);
    }

    /** 26.3 may prefer a hotbar source to avoid real offhand SWAP animations. */
    static int selectFoodSource(int selected,IntPredicate eligible,boolean preferHotbar){
        if(preferHotbar)
            for(int i=0;i<9;i++)if(i!=selected&&eligible.test(i))return i;
        for(int i=9;i<36;i++)if(eligible.test(i))return i;
        for(int i=0;i<9;i++)if(i!=selected&&eligible.test(i))return i;
        return selected>=0&&selected<9&&eligible.test(selected)?selected:Integer.MIN_VALUE;
    }

    static boolean sourceSelectionConflicts(int sourceIndex,boolean selectedMainhandSource,int selected){
        if(sourceIndex<0||sourceIndex>=9)return false;
        return selectedMainhandSource?selected!=sourceIndex:selected==sourceIndex;
    }

    /** -1 means offhand/no player-inventory slot, never a renderable source. */
    static boolean isOwnedSourceIndex(int index,int sourceIndex){
        return index>=0&&index<36&&sourceIndex>=0&&sourceIndex<36&&index==sourceIndex;
    }

    static boolean isSafeInventoryContext(boolean personalMenu,boolean noScreen,boolean vanillaInventoryScreen){
        return personalMenu&&(noScreen||vanillaInventoryScreen);
    }

    static boolean isTransactionSwapSlot(int inventoryIndex,int sourceIndex){
        return sourceIndex>=0&&sourceIndex<36
                &&(inventoryIndex==sourceIndex||inventoryIndex==40);
    }

    static boolean hasConfirmedSwap(boolean sourceOwnsOriginal,boolean offhandOwnsFood){
        return sourceOwnsOriginal&&offhandOwnsFood;
    }

    static boolean hasConfirmedRestore(boolean sourceOwnsFood,boolean offhandOwnsOriginal){
        return sourceOwnsFood&&offhandOwnsOriginal;
    }

    /** Maintain the selected-source hand only during a confirmed, brief visual restoration. */
    static boolean keepRestoredMainhandVisual(boolean idle,boolean sameOwner,
                                              boolean withinWindow,boolean selectedSource,
                                              boolean sourceRestored){
        return idle&&sameOwner&&withinWindow&&selectedSource&&sourceRestored;
    }

    /** Never let a manual use consume or place an item from an in-flight offhand SWAP. */
    static boolean shouldDeferExplicitUse(boolean active,boolean swapped,int sourceIndex){
        return active&&swapped&&sourceIndex>=0&&sourceIndex<36;
    }

    static boolean isWithinUserOverride(long tick,long deadline){
        return tick<deadline;
    }

    static boolean canRestoreOffhand(boolean foodStillOwned,boolean consumptionObserved,boolean vanillaRemainder){
        return foodStillOwned||consumptionObserved&&vanillaRemainder;
    }

    /** Never reverse an inventory SWAP while the vanilla offhand use is still active. */
    static boolean canSendRestoreSwap(long currentTick,long readyTick,boolean usingOffhand){
        return currentTick>=readyTick&&!usingOffhand;
    }

    static boolean shouldMaskPendingRestore(boolean sourceOwned,boolean offhandOwned){
        return sourceOwned&&offhandOwned;
    }

    static boolean shouldBypassSlowdown(boolean optionEnabled,boolean ownsActiveEat){
        return optionEnabled&&ownsActiveEat;
    }

    static boolean blocksInventoryClick(int source,int other,int target,int button,
                                        boolean swap,boolean bulk,boolean exposesOwnedSlot){
        if(source<0||source>=36||other<0||other>40)return false;
        return target==source||target==other
                ||swap&&(button==source||button==other)
                ||bulk&&exposesOwnedSlot;
    }

    static boolean allowWorldKeyClick(boolean swapBinding,boolean clicked,java.util.function.BooleanSupplier deferSwap){
        return clicked&&(!swapBinding||!deferSwap.getAsBoolean());
    }

    static boolean stableFor(long since,long tick,long duration){
        return since>=0&&tick>=since&&tick-since>=duration;
    }

    static long useTimeout(int duration){
        return Math.max(200L,Math.max(0,duration)+40L);
    }

    static boolean exactConsumedResult(int beforeCount,int afterCount,boolean sameFood,boolean knownRemainder){
        return beforeCount>0&&(sameFood&&afterCount==beforeCount-1
                ||beforeCount==1&&knownRemainder);
    }

    static boolean confirmConsumed(boolean vanillaFinish,boolean hungerIncreased,
                                   int beforeCount,int afterCount,boolean sameFood,boolean knownRemainder){
        return (vanillaFinish||hungerIncreased)
                &&exactConsumedResult(beforeCount,afterCount,sameFood,knownRemainder);
    }

    static boolean observedConsume(int beforeHunger,int afterHunger,int beforeCount,int afterCount,boolean sameFood){
        return afterHunger>beforeHunger||sameFood&&afterCount<beforeCount;
    }

    static boolean isRespawnBoundary(boolean sameConnection,boolean samePlayer,
                                     boolean previousPlayerDead){
        return sameConnection&&!samePlayer&&previousPlayerDead;
    }

    static boolean shouldCarrySettledRestoreAcrossLiveReplacement(boolean sameConnection,
                                                                   boolean respawnBoundary,
                                                                   boolean watchOwnedByPrevious){
        return sameConnection&&!respawnBoundary&&watchOwnedByPrevious;
    }

    static boolean shouldTrigger(boolean enabled,boolean safeMenu,
                                 boolean usingItem,boolean spectator,boolean creative,
                                 boolean canEat,int foodLevel,int threshold){
        return enabled&&safeMenu&&!usingItem&&!spectator&&!creative&&canEat&&foodLevel<=threshold;
    }
}
