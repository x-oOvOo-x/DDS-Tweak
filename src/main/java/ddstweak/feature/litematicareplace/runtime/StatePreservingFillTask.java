package ddstweak.feature.litematicareplace.runtime;

import ddstweak.feature.litematicareplace.BlockStateReplacementPlanner;
import ddstweak.feature.litematicareplace.BlockStateReplacementPlanner.Replacement;
import ddstweak.feature.litematicareplace.FillFeedbackWindow;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.scheduler.tasks.TaskFillArea;
import fi.dy.masa.litematica.selection.Box;
import fi.dy.masa.litematica.util.WorldUtils;
//#if MC >= 260200
//$$ import fi.dy.masa.malilib.util.position.IntBoundingBox;
//#else
import fi.dy.masa.malilib.util.IntBoundingBox;
//#endif
import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Changes only matching and target state generation inside the native fill task.
 * 仅改变原生填充任务的匹配及目标状态生成逻辑。
 */
final class StatePreservingFillTask extends TaskFillArea {
    private static final Logger LOGGER = LoggerFactory.getLogger("DDS Tweak/LitematicaReplace");
    private static final int MAX_SCAN_BLOCKS_PER_TICK = 65536;
    private static final long SCAN_BUDGET_NANOS = 5_000_000L;
    private final Map<BlockState, BlockState> replacements = new HashMap<>();
    private final List<Replacement> plan;
    private int scanBudget;
    private long scanDeadline;
    private long reducedBoxes, fullPlanBoxes, generatedFillCommands, fullPlanCommands;
    private long paletteSkippedSections, scannedBlocks;
    private final Map<BlockState, String> fillArguments = new LinkedHashMap<>();
    private final List<String> commands;
    private final FillFeedbackWindow feedback;
    private long startedAt;

    StatePreservingFillTask(List<Box> boxes, BlockState target, BlockState source,
                            boolean removeEntities, List<Replacement> plan) {
        super(boxes, target, source, removeEntities);
        this.plan = List.copyOf(plan);
        feedback = new FillFeedbackWindow(usesStandardFill() && Configs.Generic.COMMAND_DISABLE_FEEDBACK.getBooleanValue());
        for (Replacement pair : plan) replacements.put(pair.source(), pair.target());
        if (!useWorldEdit) {
            for (Replacement pair : plan) fillArguments.put(pair.source(), pair.fillArguments());
        }
        commands = useWorldEdit
                ? plan.stream().map(Replacement::worldEditArguments).toList()
                : List.copyOf(fillArguments.values());
    }

    private boolean usesStandardFill() {
        return isClientWorld && !useWorldEdit && ("fill".equals(fillCommand) || "minecraft:fill".equals(fillCommand));
    }

    @Override
    protected void initPhaseStartProbe() {
        if (!usesStandardFill()) {
            super.initPhaseStartProbe();
            return;
        }
        // Keep server gamerules untouched. Respect the native feedback preference locally.
        // 不查询或修改服务端规则；在客户端遵循投影的反馈设置。
        startedAt = System.nanoTime();
        shouldEnableFeedback = false;
        phase = TaskPhase.WAIT_FOR_CHUNKS;
        LOGGER.debug("Fill startup: gameruleProbe=skipped, hideSuccess={}", feedback.hidesSuccess());
    }

    @Override
    public boolean execute(ProfilerFiller profiler) {
        scanBudget = MAX_SCAN_BLOCKS_PER_TICK;
        scanDeadline = System.nanoTime() + SCAN_BUDGET_NANOS;
        return super.execute(profiler);
    }

    @Override
    protected void queueFillCommandForBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        if (useWorldEdit) {
            queuedCommands.offer(String.format(Locale.ROOT, "/pos1 %d,%d,%d", minX, minY, minZ));
            queuedCommands.offer(String.format(Locale.ROOT, "/pos2 %d,%d,%d", maxX, maxY, maxZ));
            for (String command : commands) queuedCommands.offer("/replace " + command);
        } else {
            String prefix = String.format(Locale.ROOT, "%s %d %d %d %d %d %d ", fillCommand,
                    minX, minY, minZ, maxX, maxY, maxZ);
            List<Replacement> selected = selectPairs(minX, minY, minZ, maxX, maxY, maxZ);
            fullPlanCommands += plan.size();
            generatedFillCommands += selected.size();
            if (selected == plan) fullPlanBoxes++;
            else reducedBoxes++;
            for (Replacement pair : selected) {
                queuedCommands.offer(prefix + fillArguments.get(pair.source()) + useStrict);
            }
        }
    }

    /**
     * Read only the real client's fully loaded chunks immediately before building
     * the native command queue. Never skip states based on an incomplete observation.
     * 在原生命令生成前读取真实世界；不完整观察不缩减状态。
     */
    private List<Replacement> selectPairs(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        if (!usesStandardFill() || clientWorld == null || mc.level != clientWorld) return plan;
        if (minX > maxX || minY > maxY || minZ > maxZ || scanExpired()) return plan;

        var observation = new BlockStateReplacementPlanner.Observation(plan);
        int initialBudget = scanBudget;
        try {
            for (int cx = minX >> 4; cx <= (maxX >> 4); cx++) {
                int x0 = Math.max(minX, cx << 4) & 15;
                int x1 = Math.min(maxX, (cx << 4) + 15) & 15;
                for (int cz = minZ >> 4; cz <= (maxZ >> 4); cz++) {
                    if (scanExpired()) return plan;
                    var chunk = clientWorld.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                    if (chunk == null) return plan;
                    int z0 = Math.max(minZ, cz << 4) & 15;
                    int z1 = Math.min(maxZ, (cz << 4) + 15) & 15;
                    for (int sy = minY >> 4; sy <= (maxY >> 4); sy++) {
                        if (scanExpired()) return plan;
                        int index = chunk.getSectionIndexFromSectionY(sy);
                        if (index < 0 || index >= chunk.getSections().length) return plan;
                        LevelChunkSection section = chunk.getSection(index);
                        if (section == null) return plan;
                        int y0 = Math.max(minY, sy << 4) & 15;
                        int y1 = Math.min(maxY, (sy << 4) + 15) & 15;
                        if (!observation.scanSection(x0, y0, z0, x1, y1, z1,
                                section::maybeHas, section::getBlockState, this::consumeScanBudget)) return plan;
                        if (observation.allFound()) return plan;
                    }
                }
            }
            return observation.result();
        } finally {
            paletteSkippedSections += observation.skippedSections();
            scannedBlocks += initialBudget - scanBudget;
        }
    }

    private boolean scanExpired() {
        return System.nanoTime() - scanDeadline >= 0;
    }

    private boolean consumeScanBudget() {
        if (scanBudget <= 0 || ((scanBudget & 255) == 0 && scanExpired())) return false;
        scanBudget--;
        return true;
    }

    @Override
    protected void sendCommand(String command, LocalPlayer player) {
        if (usesStandardFill() && command.startsWith(fillCommand + " ") && command.contains(" replace ")) {
            if (startedAt != 0) {
                LOGGER.debug("Fill startup: firstCommandDelayMs={}", (System.nanoTime() - startedAt) / 1_000_000L);
                startedAt = 0;
            }
            ReplacementFeedback.sendOwned(feedback, player.connection, command,
                    () -> super.sendCommand(command, player));
            return;
        }
        super.sendCommand(command, player);
    }

    @Override
    protected void onStop() {
        try {
            super.onStop();
        } finally {
            ReplacementFeedback.finish(feedback);
            if (isClientWorld && !useWorldEdit) {
                LOGGER.debug("Fill generation: reducedBoxes={}, fullPlanBoxes={}, generatedCommands={}, fullPlanCommands={}, paletteSkippedSections={}, scannedBlocks={}, finished={}",
                        reducedBoxes, fullPlanBoxes, generatedFillCommands, fullPlanCommands, paletteSkippedSections, scannedBlocks, finished);
            }
        }
    }

    @Override
    protected void printCompletionMessage() {
        // Do not create a new task message while logging out or changing worlds.
        // 退出或切换世界时不新增本任务提示。
        if (isInWorld() && mc.level == clientWorld) super.printCompletionMessage();
    }

    @Override
    protected void directFillBox(IntBoundingBox box, boolean removeEntities) {
        if (removeEntities) directRemoveEntities(box, world);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        WorldUtils.setShouldPreventBlockUpdates(world, true);
        try {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    for (int y = box.maxY(); y >= box.minY(); y--) {
                        pos.set(x, y, z);
                        BlockState target = replacements.get(world.getBlockState(pos));
                        if (target != null && world.getBlockEntity(pos) == null) world.setBlock(pos, target, 0x32);
                    }
                }
            }
        } finally {
            WorldUtils.setShouldPreventBlockUpdates(world, false);
        }
    }
}
