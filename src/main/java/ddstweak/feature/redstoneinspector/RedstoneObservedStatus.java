package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
/**
 * Only describes properties present in the client-synchronized BlockState.
 * 仅描述客户端同步 BlockState 中实际存在的属性。
 */
public enum RedstoneObservedStatus {
    SIGNAL_PRESENT(true), SIGNAL_ABSENT(false),
    TRIGGERED(true), NOT_TRIGGERED(false),
    LOCKED(true), UNLOCKED(false),
    EXTENDED(true), RETRACTED(false),
    LIT(true), UNLIT(false),
    UNKNOWN(false);

    private final boolean active;

    RedstoneObservedStatus(boolean active) {
        this.active = active;
    }

    public boolean isActive() {
        return active;
    }

    public static RedstoneObservedStatus of(RedstoneBlockObservation observation) {
        String id = observation.blockId();
        if (id.equals("minecraft:redstone_block")) return SIGNAL_PRESENT;
        if (id.equals("minecraft:hopper")) {
            Boolean enabled = observation.booleanProperty("enabled");
            if (enabled != null) return enabled ? UNLOCKED : LOCKED;
        }
        if (id.equals("minecraft:repeater") && Boolean.TRUE.equals(observation.booleanProperty("locked"))) {
            return LOCKED;
        }
        Integer power = observation.signalStrength();
        if (power != null) return power > 0 ? SIGNAL_PRESENT : SIGNAL_ABSENT;
        Boolean triggered = observation.booleanProperty("triggered");
        if (triggered != null) return triggered ? TRIGGERED : NOT_TRIGGERED;
        Boolean powered = observation.booleanProperty("powered");
        if (powered != null) return powered ? SIGNAL_PRESENT : SIGNAL_ABSENT;
        Boolean extended = observation.booleanProperty("extended");
        if (extended != null) return extended ? EXTENDED : RETRACTED;
        Boolean lit = observation.booleanProperty("lit");
        if (lit != null) return lit ? LIT : UNLIT;
        return UNKNOWN;
    }
}
//#endif
