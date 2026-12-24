package ddstweak.mixin.feature.commandsuggestions;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.SuggestionContext;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import ddstweak.config.Configs;
import ddstweak.feature.commandsuggestions.PlayerSuggestionPriority;
import ddstweak.integration.dds.playerinventory.PlayerInventoryTargetType;
import ddstweak.integration.provider.PlayerIdentityResolver;
import ddstweak.platform.minecraft.MinecraftCompat;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
//#if MC >= 260400
//$$ import net.minecraft.commands.SuggestionBox;
//#endif
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reorders the vanilla display list after Brigadier matching.
 * 在 Brigadier 匹配完成后调整显示候选，不修改服务端数据。
 */
@Mixin(CommandSuggestions.class)
public abstract class CommandSuggestionsPriorityMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private EditBox input;
    //#if MC >= 260400
    //$$ @Shadow private SuggestionBox.Result currentParse;
    //#else
    @Shadow private ParseResults<?> currentParse;
    //#endif

    @Inject(method = "sortSuggestions", at = @At("RETURN"), cancellable = true, require = 1)
    private void ddstweak$prioritizePlayers(Suggestions suggestions, CallbackInfoReturnable<List<Suggestion>> cir) {
        if (!Configs.Tweaks.COMMAND_SUGGESTION_PLAYER_PRIORITY.getBooleanValue()
                || minecraft == null || input == null) return;
        String value = input.getValue();
        int cursor = input.getCursorPosition();
        if (!value.startsWith("/") || cursor != value.length() || suggestions == null
                || suggestions.getRange().getStart() > cursor) return;
        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null) return;
        Map<String, Boolean> names = new HashMap<>();
        for (PlayerInfo info : connection.getOnlinePlayers()) {
            String name = MinecraftCompat.gameProfileName(info.getProfile());
            UUID uuid = MinecraftCompat.gameProfileId(info.getProfile());
            if (name == null || uuid == null) continue;
            String key = name.toLowerCase(Locale.ROOT);
            boolean fake = PlayerIdentityResolver.resolve(uuid) == PlayerInventoryTargetType.FAKE;
            Boolean previous = names.putIfAbsent(key, fake);
            // Different UUIDs with the same normalized name are ambiguous even if their type matches.
            // 同名不同 UUID 无论真假分类是否一致都不能推定唯一身份。
            if (previous != null) return;
        }
        String entered = value.substring(suggestions.getRange().getStart(), cursor);
        List<Suggestion> vanilla = cir.getReturnValue();
        // The legacy client can expose an incomplete suggestion context for mixed /tp targets.
        // 旧版 /tp 混合目标的补全上下文可能不完整，使用候选内容作为受限后备证据。
        //#if MC >= 260400
        //$$ ParseResults<?> parse = currentParse == null ? null : currentParse.parseResults();
        //#else
        ParseResults<?> parse = currentParse;
        //#endif
        boolean parsedTarget = parse != null && ddstweak$isPlayerTarget(parse, cursor);
        if (!parsedTarget && !(PlayerSuggestionPriority.supportsLegacyTargetCommand(value)
                && PlayerSuggestionPriority.hasPlayerAndSelectorCandidates(vanilla, names))) return;
        List<Suggestion> reordered = PlayerSuggestionPriority.reorder(vanilla, entered, names);
        if (reordered != vanilla) cir.setReturnValue(reordered);
    }

    private static boolean ddstweak$isPlayerTarget(ParseResults<?> parse, int cursor) {
        SuggestionContext<?> context = parse.getContext().findSuggestionContext(cursor);
        if (context == null || context.parent == null) return false;
        for (CommandNode<?> node : context.parent.getChildren()) {
            if (!(node instanceof ArgumentCommandNode)) continue;
            ArgumentType<?> type = ((ArgumentCommandNode<?, ?>) node).getType();
            if (type instanceof EntityArgument || type instanceof GameProfileArgument) return true;
        }
        return false;
    }
}
