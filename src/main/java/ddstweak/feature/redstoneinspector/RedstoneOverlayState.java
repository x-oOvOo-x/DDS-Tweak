package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
/**
 * Presentation category derived from observed client BlockState, not server updates.
 * 根据客户端已观察到的方块状态确定显示类别，不推断服务端待处理更新。
 */
public enum RedstoneOverlayState {
    SOURCE_ACTIVE,
    LOCKED,
    ACTIVE,
    HOPPER_UNLOCKED,
    BUD_CANDIDATE,
    HIDDEN;

    public static RedstoneOverlayState of(RedstoneBlockObservation observation, boolean qcCandidate) {
        if (observation == null) return HIDDEN;

        RedstoneObservedStatus status = RedstoneObservedStatus.of(observation);
        if (status == RedstoneObservedStatus.LOCKED) return LOCKED;
        if (status.isActive()) {
            // Multi-role components are shown as receivers/actuators (red), not sources (pink).
            if (observation.hasRole(RedstoneRole.SIGNAL_RECEIVER)
                    || observation.hasRole(RedstoneRole.ACTUATOR)) return ACTIVE;
            return observation.hasRole(RedstoneRole.SIGNAL_SOURCE) ? SOURCE_ACTIVE : ACTIVE;
        }
        if ("minecraft:hopper".equals(observation.blockId())
                && status == RedstoneObservedStatus.UNLOCKED) return HOPPER_UNLOCKED;
        if (qcCandidate && RedstoneBlockCatalog.isQuasiConnectivityBlock(observation.blockId())
                && (status == RedstoneObservedStatus.RETRACTED
                    || status == RedstoneObservedStatus.NOT_TRIGGERED)) {
            return BUD_CANDIDATE;
        }
        return HIDDEN;
    }
}
//#endif
