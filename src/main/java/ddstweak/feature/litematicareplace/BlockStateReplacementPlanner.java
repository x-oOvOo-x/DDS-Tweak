package ddstweak.feature.litematicareplace;

//#if MC >= 12111
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Builds exact state pairs without reading or changing the world.
 * 生成精确的状态替换对，不读取或修改世界。
 */
public final class BlockStateReplacementPlanner {
    private BlockStateReplacementPlanner() {}

    public record Replacement(BlockState source, BlockState target) {
        /**
         * Uses vanilla serialization to retain every source property in the replace predicate.
         * 使用原版序列化，确保替换过滤条件包含源方块的全部属性。
         */
        public String fillArguments() {
            return BlockStateParser.serialize(target) + " replace " + BlockStateParser.serialize(source);
        }

        public String worldEditArguments() {
            return BlockStateParser.serialize(source) + " " + BlockStateParser.serialize(target);
        }
    }

    /** A validated single-state pair already has exactly the native replacement semantics. */
    public static boolean needsEnhancedTask(List<Replacement> plan) {
        if (plan.isEmpty()) throw new IllegalArgumentException("Empty replacement");
        return plan.size() > 1;
    }

    @FunctionalInterface
    public interface SectionReader {
        BlockState get(int x, int y, int z);
    }

    /**
     * Collects exact states from section-local coordinates. Palette checks can
     * rule out missing states, but only actual reads can confirm their presence.
     * Palette 仅用于排除；必须实际读取选区内方块才能确认状态存在。
     */
    public static final class Observation {
        private final List<Replacement> plan;
        private final Set<BlockState> remaining = new HashSet<>();
        private boolean incomplete;
        private int skippedSections;

        public Observation(List<Replacement> plan) {
            this.plan = plan;
            for (Replacement pair : plan) remaining.add(pair.source());
        }

        public boolean allFound() {
            return remaining.isEmpty();
        }

        public boolean scanSection(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                   Predicate<Predicate<BlockState>> maybeHas, SectionReader read,
                                   BooleanSupplier canRead) {
            if (incomplete) return false;
            if (allFound()) return true;
            if (!maybeHas.test(remaining::contains)) {
                skippedSections++;
                return true;
            }
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    for (int x = minX; x <= maxX; x++) {
                        if (!canRead.getAsBoolean()) {
                            incomplete = true;
                            return false;
                        }
                        remaining.remove(read.get(x, y, z));
                        if (allFound()) return true;
                    }
                }
            }
            return true;
        }

        /** Call after every intersecting section was visited; incomplete scans never exclude states. */
        public List<Replacement> result() {
            if (incomplete || allFound()) return plan;
            return plan.stream().filter(pair -> !remaining.contains(pair.source())).toList();
        }

        public int skippedSections() {
            return skippedSections;
        }
    }

    /** Air replacement belongs to Litematica's native task, not state mapping.
     * 涉及空气时由投影原生任务处理，不进行状态映射。
     */
    public static boolean usesNativeAirReplacement(BlockState source, BlockState target) {
        return source.isAir() || target.isAir();
    }

    public static List<Replacement> plan(Block source, Block target) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        if (source == target) return List.of();
        if (source.defaultBlockState().isAir() || target.defaultBlockState().isAir()
                || source instanceof EntityBlock || target instanceof EntityBlock
                || source.getStateDefinition().getPossibleStates().stream().anyMatch(BlockState::hasBlockEntity)
                || target.getStateDefinition().getPossibleStates().stream().anyMatch(BlockState::hasBlockEntity)) {
            throw new IllegalArgumentException("Air and block entities are not supported");
        }

        List<Replacement> replacements = new ArrayList<>();
        for (BlockState sourceState : source.getStateDefinition().getPossibleStates()) {
            BlockState targetState = target.defaultBlockState();
            if (sourceState.getProperties().size() != targetState.getProperties().size()) {
                throw new IllegalArgumentException("Different property sets");
            }
            for (Property<?> sourceProperty : sourceState.getProperties()) {
                Property<?> targetProperty = target.getStateDefinition().getProperty(sourceProperty.getName());
                if (targetProperty == null) {
                    throw new IllegalArgumentException("Missing target property: " + sourceProperty.getName());
                }
                targetState = inherit(targetState, targetProperty, serializedValue(sourceState, sourceProperty));
            }
            replacements.add(new Replacement(sourceState, targetState));
        }
        return List.copyOf(replacements);
    }

    private static <T extends Comparable<T>> String serializedValue(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static <T extends Comparable<T>> BlockState inherit(BlockState state, Property<T> property, String value) {
        T parsed = property.getValue(value).orElseThrow(
                () -> new IllegalArgumentException("Unsupported value " + property.getName() + "=" + value));
        return state.setValue(property, parsed);
    }
}
//#endif
