package ddstweak.feature.redstoneinspector;

//#if MC >= 12111
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Reads one already-loaded client block; it never requests or loads a chunk. */
public final class RedstoneStateReader {
    private RedstoneStateReader() {}

    public static Optional<RedstoneBlockObservation> read(ClientLevel level, BlockPos position) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread() || level == null || level != minecraft.level || position == null) {
            return Optional.empty();
        }
        if (!level.hasChunkAt(position)) return Optional.empty();

        BlockPos immutablePos = position.immutable();
        BlockState state = level.getBlockState(immutablePos);
        String blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        var roles = RedstoneBlockCatalog.classify(blockId);
        if (roles.isEmpty()) return Optional.empty();

        Map<String, String> properties = new LinkedHashMap<>();
        for (Property<?> property : state.getProperties()) {
            properties.put(property.getName(), propertyValueName(state, property));
        }
        return Optional.of(new RedstoneBlockObservation(
                level.dimension().toString(), immutablePos, blockId, roles, properties,
                RedstoneBlockObservation.Evidence.CLIENT_SYNCHRONIZED_BLOCK_STATE));
    }

    private static <T extends Comparable<T>> String propertyValueName(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }
}
//#endif
