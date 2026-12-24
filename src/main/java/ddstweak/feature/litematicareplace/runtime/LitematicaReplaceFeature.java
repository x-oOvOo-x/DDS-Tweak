package ddstweak.feature.litematicareplace.runtime;

import com.google.common.collect.ImmutableList;
import ddstweak.config.Configs;
import ddstweak.feature.litematicareplace.BlockStateReplacementPlanner;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.scheduler.TaskScheduler;
import fi.dy.masa.litematica.selection.AreaSelection;
import fi.dy.masa.litematica.selection.Box;
import fi.dy.masa.litematica.tool.ToolMode;
import fi.dy.masa.litematica.util.EntityUtils;
import fi.dy.masa.malilib.gui.Message.MessageType;
import fi.dy.masa.malilib.util.InfoUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Owns the enhanced Replace Block route before any native execution branch.
 * 在原生执行分支之前统一决定增强替换路径。
 */
public final class LitematicaReplaceFeature {
    private static final Logger LOGGER = LoggerFactory.getLogger("DDS Tweak/LitematicaReplace");

    private LitematicaReplaceFeature() {}

    public static boolean handle(Minecraft mc, BlockState target, BlockState source) {
        if (!Configs.Tweaks.LITEMATICA_REPLACE_PRESERVE_STATE.getBooleanValue()
                || DataManager.getToolMode() != ToolMode.REPLACE_BLOCK) return false;

        // Leave native creative/selection errors and every other tool mode untouched.
        // 原生创造模式与选区错误仍交给投影处理。
        if (mc.player == null || !EntityUtils.isCreativeMode(mc.player)) return false;
        AreaSelection area = DataManager.getSelectionManager().getCurrentSelection();
        if (area == null || area.getAllSubRegionBoxes().isEmpty()) return false;
        Box selected = area.getSelectedSubRegionBox();
        List<Box> boxes = selected != null ? ImmutableList.of(selected) : ImmutableList.copyOf(area.getAllSubRegionBoxes());

        if (source == null || target == null) return reject("invalid");
        if (BlockStateReplacementPlanner.usesNativeAirReplacement(source, target)) return false;
        if (source.getBlock() == target.getBlock()) return reject("same");

        List<BlockStateReplacementPlanner.Replacement> plan;
        try {
            plan = BlockStateReplacementPlanner.plan(source.getBlock(), target.getBlock());
        } catch (IllegalArgumentException exception) {
            return reject("invalid");
        }

        if (!BlockStateReplacementPlanner.needsEnhancedTask(plan)) return false;

        LOGGER.info("build={} route={} states={} boxes={} source={} target={}",
                LitematicaReplaceAvailability.buildRevision(), mc.hasSingleplayerServer() ? "LOCAL" : "COMMANDS",
                plan.size(), boxes.size(), source.getBlock(), target.getBlock());
        int interval = fi.dy.masa.litematica.config.Configs.Generic.COMMAND_TASK_INTERVAL.getIntegerValue();
        TaskScheduler.getServerInstanceIfExistsOrClient().scheduleTask(
                new StatePreservingFillTask(boxes, target, source, false, plan), interval);
        InfoUtils.showGuiOrInGameMessage(MessageType.INFO, "litematica.message.scheduled_task_added");
        return true;
    }

    private static boolean reject(String reason) {
        LOGGER.warn("Enhanced replacement rejected: {}", reason);
        InfoUtils.showGuiOrInGameMessage(MessageType.ERROR, "dds-tweak.litematica_replace." + reason);
        return true;
    }
}
