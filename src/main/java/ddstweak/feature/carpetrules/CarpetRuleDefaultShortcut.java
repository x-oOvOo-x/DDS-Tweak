package ddstweak.feature.carpetrules;

/** Safety gates for removing a saved default by right-clicking its icon. */
final class CarpetRuleDefaultShortcut {
    enum Result { REMOVE, NOT_SAVED, UNKNOWN, UNAVAILABLE }

    private CarpetRuleDefaultShortcut(){}

    static Result evaluate(int savedState,boolean permitted){
        if(savedState==2)return Result.NOT_SAVED;
        if(savedState!=1)return Result.UNKNOWN;
        return permitted?Result.REMOVE:Result.UNAVAILABLE;
    }
}
