package ddstweak.feature.materialsupply;

/**
 * A Litematica pick/swap can temporarily suppress its next Easy Place hook
 * during the configurable swap interval. Only retry an already-funded intent.
 */
public final class MaterialSupplyRetryPolicy {
    private MaterialSupplyRetryPolicy(){}

    // A target is completed only when it changes after the funded request
    // and the block type becomes the actual required item.
    /**
     * Printer's MATERIAL_UNAVAILABLE event also represents reserve-limit and
     * retrieval-wait states. SMS may top up reserve-blocked stock, but must not
     * race an active native retrieval.
     */
    public static boolean shouldRequestPrinterShortage(String taskEvent,String printerReason,
                                                       boolean hasCarriedFallback,boolean nativeIdle){
        return "MATERIAL_UNAVAILABLE".equals(taskEvent)
                &&("missing_material".equals(printerReason)
                ||"reserve_limit".equals(printerReason))
                &&!hasCarriedFallback
                &&nativeIdle;
    }

    static boolean noWithdrawalNeeded(String status){
        return "already_available".equals(status)||"already_placed".equals(status);
    }

    // The server has not committed a transfer when its chosen destination slot
    // changes during source scanning. Retry with a fresh request ID and slot.
    static boolean retryWithNewRequestId(String status){
        return "continue".equals(status)||"inventory_changed".equals(status);
    }

    static boolean targetCompleted(boolean changedSinceRequest,boolean expectedBlock){
        return changedSinceRequest&&expectedBlock;
    }

    static double validGazeReach(double nativeReach,double fallback){
        return Double.isFinite(nativeReach)&&nativeReach>=1.0
                &&nativeReach<=128.0?nativeReach:fallback;
    }

    static boolean shouldPrefetchPosition(boolean recentlyHandled,
                                          boolean matchesWorld,boolean hasRequiredItem){
        return !recentlyHandled&&!matchesWorld&&!hasRequiredItem;
    }

    static boolean gazeReady(int consecutiveSamples,boolean nativeHold){
        return nativeHold||consecutiveSamples>=2;
    }

    static long continuationRetryAt(long now,long lastSend,long interval){
        return Math.max(now,lastSend+interval);
    }

    static boolean keepGazeReservation(boolean sameSession,boolean sameItem,
                                       boolean itemStillInInventory){
        return sameSession&&sameItem&&itemStillInInventory;
    }

    static boolean shouldGazePrefetch(boolean singleMode,boolean eligible,
                                      boolean hasMaterial,boolean inFlight,boolean reserved){
        return singleMode&&eligible&&!hasMaterial&&!inFlight&&!reserved;
    }

    static boolean shouldContinueSchematicSupply(boolean enabled,boolean printerPath,boolean easyPlaceEnabled){
        return enabled&&(printerPath||easyPlaceEnabled);
    }

    static boolean retargetForDiscreteClick(boolean sameItem,boolean samePath,
                                            boolean nativeHold,boolean handAvailable){
        return sameItem&&samePath&&!nativeHold&&!handAvailable;
    }

    static boolean retargetHeldPlacement(boolean sameItem,boolean nativeHold){
        return sameItem&&nativeHold;
    }

    static boolean waitForNativeHeldPick(boolean nativeHold,boolean handAvailable,
                                         boolean materialInInventory){
        return nativeHold&&!handAvailable&&materialInInventory;
    }

    static boolean releaseToNative(boolean handAvailable){
        // The native picker has already run before this hook. Delivery alone
        // cannot release a held placement after that picker failed to select it.
        return handAvailable;
    }

    static boolean awaitingReply(long retryAtNanos){
        return retryAtNanos==0L;
    }

    static boolean suppressPrinterRequest(String itemId,String trackedItem,long now,long deadline){
        return itemId.equals(trackedItem)&&waitingForPrinterSync(now,deadline);
    }

    static boolean waitingForPrinterSync(long now,long deadline){
        return now<deadline;
    }

    static boolean preferLegacySinglePrinterRequest(boolean printerPath,boolean singleRefill,
                                                    boolean legacyChannelAvailable){
        return printerPath&&singleRefill&&legacyChannelAvailable;
    }

    static boolean inventoryCountIncreased(int before,int current){
        return current>before;
    }

    static boolean promoteGazeClick(boolean sameItem,boolean nativeHold){
        return sameItem&&!nativeHold;
    }

    static int requestCount(boolean single,int requested){
        return single?1:requested;
    }

    static boolean retryWithoutHook(boolean invoked,boolean hookReached,
                                    int attempts,int maximum,long now,long deadline){
        return invoked&&!hookReached&&attempts<maximum&&now<deadline;
    }

    static boolean waitForHand(boolean invoked,boolean hookReached,
                               boolean handUnavailable,boolean previouslyWaiting,
                               long now,long deadline){
        return invoked&&now<deadline
                &&(hookReached&&handUnavailable||!hookReached&&previouslyWaiting);
    }
}
