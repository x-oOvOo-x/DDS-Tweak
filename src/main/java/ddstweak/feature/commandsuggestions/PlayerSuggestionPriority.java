package ddstweak.feature.commandsuggestions;

import com.mojang.brigadier.suggestion.Suggestion;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Stable display-only ordering for player names, selectors and location suggestions.
 * 对玩家、选择器及坐标候选稳定排序，不修改原始补全对象。
 */
public final class PlayerSuggestionPriority {
    private static final Pattern COORDINATE_TOKEN = Pattern.compile(
            "(?:[~^](?:[-+]?(?:\\d+(?:\\.\\d*)?|\\.\\d+))?|[-+]?(?:\\d+(?:\\.\\d*)?|\\.\\d+))");

    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    private PlayerSuggestionPriority() {}

    /**
     * Only known vanilla commands use the conservative context fallback.
     * 仅明确的原版玩家目标命令可以在缺少 Brigadier 上下文时启用后备判断。
     */
    public static boolean supportsLegacyTargetCommand(String input) {
        if (input == null || !input.startsWith("/")) return false;
        int space = input.indexOf(' ');
        if (space < 2) return false;
        String command = input.substring(1, space).toLowerCase(Locale.ROOT);
        switch (command) {
            case "tp": case "teleport":
            case "msg": case "tell": case "w":
            case "give": case "effect": case "gamemode":
            case "kill": case "clear": case "enchant":
                return true;
            default:
                return false;
        }
    }

    public static List<Suggestion> reorder(List<Suggestion> vanilla, String entered, Map<String, Boolean> onlineNames) {
        if (vanilla == null || vanilla.size() < 2 || entered == null || entered.startsWith("@")
                || isCoordinate(entered) || onlineNames == null) return vanilla;

        int start = vanilla.get(0).getRange().getStart();
        int end = vanilla.get(0).getRange().getEnd();
        int firstGroup = -1;
        boolean mixed = false;
        for (Suggestion suggestion : vanilla) {
            if (suggestion.getRange().getStart() != start || suggestion.getRange().getEnd() != end) return vanilla;
            int group = group(suggestion.getText(), onlineNames);
            // Unknown entries can be custom plugin arguments: never reorder an ambiguous list.
            // 未知候选可能是插件参数，遇到歧义保持原版顺序。
            if (group < 0) return vanilla;
            if (firstGroup < 0) firstGroup = group;
            else if (firstGroup != group) mixed = true;
        }
        if (!mixed) return vanilla;

        List<Suggestion> result = new ArrayList<>(vanilla);
        result.sort(Comparator.comparingInt((Suggestion s) -> matchRank(s.getText(), entered))
                .thenComparingInt(s -> group(s.getText(), onlineNames)));
        return result;
    }

    /**
     * Evidence-only fallback for legacy Brigadier context differences.
     * 旧版参数上下文无法识别时，仅在玩家名和选择器同时出现才允许分组。
     */
    public static boolean hasPlayerAndSelectorCandidates(List<Suggestion> candidates, Map<String, Boolean> onlineNames) {
        if (candidates == null || onlineNames == null) return false;
        boolean hasPlayer = false, hasSelector = false;
        for (Suggestion suggestion : candidates) {
            int group = group(suggestion.getText(), onlineNames);
            if (group < 0) return false;
            if (group <= 2) hasPlayer = true;
            if (group == 3) hasSelector = true;
        }
        return hasPlayer && hasSelector;
    }

    private static int group(String text, Map<String, Boolean> onlineNames) {
        Boolean fake = onlineNames.get(text.toLowerCase(Locale.ROOT));
        if (fake != null) return fake ? 1 : 0;
        if (text.length() == 2 && text.charAt(0) == '@' && "aenprs".indexOf(text.charAt(1)) >= 0) return 3;
        if (isCoordinate(text)) return 4;
        // A player-like suggestion absent from the player list is not a known real player.
        // 不在在线列表中的名称不得排在已知玩家或已确认假人之前。
        return PLAYER_NAME.matcher(text).matches() ? 2 : -1;
    }

    private static boolean isCoordinate(String text) {
        if (text == null || text.isEmpty()) return false;
        String[] tokens = text.trim().split("\\s+");
        if (tokens.length < 1 || tokens.length > 3) return false;
        for (String token : tokens) {
            if (!COORDINATE_TOKEN.matcher(token).matches()) return false;
        }
        return true;
    }

    private static int matchRank(String text, String entered) {
        if (entered.isEmpty() || text.equalsIgnoreCase(entered)) return 0;
        return text.regionMatches(true, 0, entered, 0, entered.length()) ? 1 : 2;
    }
}
