package ddstweak.feature.commandsuggestions;

import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PlayerSuggestionPriorityTest {
    private static Suggestion s(String text) { return new Suggestion(StringRange.at(4), text); }

    private static Map<String, Boolean> online() {
        Map<String, Boolean> players = new HashMap<>();
        players.put("alex", false);
        players.put("bob", false);
        players.put("x00", true);
        return players;
    }

    @Test void stablePlayersBeforeFakeBeforeSelectors() {
        Suggestion fake = s("x00"), bob = s("Bob"), selectorA = s("@a"), alex = s("Alex"), selectorE = s("@e");
        List<Suggestion> sorted = PlayerSuggestionPriority.reorder(
                Arrays.asList(selectorA, fake, bob, selectorE, alex), "", online());
        assertEquals(Arrays.asList(bob, alex, fake, selectorA, selectorE), sorted);
        assertSame(bob, sorted.get(0));
    }

    @Test void screenshotMixedCoordinatesDoNotDisablePlayerGrouping() {
        Suggestion x = s("299.87"), xy = s("299.87 63.00"), xyz = s("299.87 63.00 545.49");
        Suggestion selectorA = s("@a"), selectorE = s("@e"), fake = s("x00"), real = s("Alex");
        List<Suggestion> vanilla = Arrays.asList(x, xy, xyz, selectorA, selectorE, fake, real);
        List<Suggestion> sorted = PlayerSuggestionPriority.reorder(vanilla, "", online());
        assertEquals(Arrays.asList(real, fake, selectorA, selectorE, x, xy, xyz), sorted);
        assertSame(x, sorted.get(4));
    }

    @Test void coordinateInputKeepsVanillaRelevance() {
        List<Suggestion> vanilla = Arrays.asList(s("299.87"), s("299.87 63.00"), s("@a"), s("x00"));
        assertSame(vanilla, PlayerSuggestionPriority.reorder(vanilla, "299", online()));
        assertSame(vanilla, PlayerSuggestionPriority.reorder(vanilla, "~", online()));
        assertSame(vanilla, PlayerSuggestionPriority.reorder(vanilla, "^", online()));
    }

    @Test void selectorsAndAbsoluteCoordinatesAreRecognizedWithoutGuessingOtherNames() {
        List<Suggestion> vanilla = Arrays.asList(s("@a"), s("~ ~ ~"), s("x00"), s("Alex"));
        assertEquals(Arrays.asList(s("Alex"), s("x00"), s("@a"), s("~ ~ ~")),
                PlayerSuggestionPriority.reorder(vanilla, "", online()));

        List<Suggestion> unknownSelector = Arrays.asList(s("Alex"), s("@x"), s("x00"));
        assertSame(unknownSelector, PlayerSuggestionPriority.reorder(unknownSelector, "", online()));
    }

    @Test void typedSelectorUsesVanilla() {
        List<Suggestion> input = Arrays.asList(s("@e"), s("@a"), s("Alex"));
        assertSame(input, PlayerSuggestionPriority.reorder(input, "@", online()));
    }

    @Test void exactFakeMatchBeatsLongerRealName() {
        Map<String, Boolean> players = online();
        players.put("x001", false);
        Suggestion real = s("x001"), fake = s("x00");
        assertEquals(Arrays.asList(fake, real),
                PlayerSuggestionPriority.reorder(Arrays.asList(real, fake), "x00", players));
    }

    @Test void unknownValueFallsBack() {
        List<Suggestion> input = Arrays.asList(s("Alex"), s("plugin:offline_scoreholder"), s("@a"));
        assertSame(input, PlayerSuggestionPriority.reorder(input, "", online()));
        assertSame(input, PlayerSuggestionPriority.reorder(input, "", new HashMap<>()));
    }

    @Test void legacyMixedTargetWithoutCompleteOnlinePlayerListStillSorts() {
        Map<String, Boolean> limited = new HashMap<>();
        limited.put("alex", false);
        Suggestion selector = s("@a"), missingFake = s("_x00_0ox_"), real = s("Alex");
        List<Suggestion> vanilla = Arrays.asList(selector, missingFake, real, s("~"), s("~ ~"));
        assertTrue(PlayerSuggestionPriority.hasPlayerAndSelectorCandidates(vanilla, limited));
        assertEquals(Arrays.asList(real, missingFake, selector, s("~"), s("~ ~")),
                PlayerSuggestionPriority.reorder(vanilla, "", limited));
    }

    @Test void unresolvedNamesDoNotPrecedeKnownPlayersOrConfirmedFakes() {
        Suggestion unknown = s("UnlistedName"), knownReal = s("Alex"),
                knownFake = s("x00"), selector = s("@p");
        List<Suggestion> vanilla = Arrays.asList(unknown, selector, knownFake, knownReal);
        assertEquals(Arrays.asList(knownReal, knownFake, unknown, selector),
                PlayerSuggestionPriority.reorder(vanilla, "", online()));
        assertTrue(PlayerSuggestionPriority.hasPlayerAndSelectorCandidates(vanilla, online()));
    }

    @Test void legacyFallbackIsLimitedToKnownPlayerTargetCommands() {
        assertTrue(PlayerSuggestionPriority.supportsLegacyTargetCommand("/tp "));
        assertTrue(PlayerSuggestionPriority.supportsLegacyTargetCommand("/teleport "));
        assertTrue(PlayerSuggestionPriority.supportsLegacyTargetCommand("/msg Alex"));
        assertTrue(PlayerSuggestionPriority.supportsLegacyTargetCommand("/give "));
        assertFalse(PlayerSuggestionPriority.supportsLegacyTargetCommand("/scoreboard players "));
        assertFalse(PlayerSuggestionPriority.supportsLegacyTargetCommand("/team "));
        assertFalse(PlayerSuggestionPriority.supportsLegacyTargetCommand("/plugincommand "));
        assertFalse(PlayerSuggestionPriority.supportsLegacyTargetCommand("/tp"));
    }

    @Test void unrecognizedPluginNamesDoNotTriggerLegacyFallback() {
        List<Suggestion> vanilla = Arrays.asList(s("@a"), s("a_custom_plugin_value"), s("Alex"));
        assertFalse(PlayerSuggestionPriority.hasPlayerAndSelectorCandidates(vanilla, online()));
        assertSame(vanilla, PlayerSuggestionPriority.reorder(vanilla, "", online()));
    }

    @Test void selectorsOnlyAndCoordinatesOnlyAreNotPlayerTargets() {
        assertFalse(PlayerSuggestionPriority.hasPlayerAndSelectorCandidates(
                Arrays.asList(s("@a"), s("@e"), s("~")), online()));
        assertFalse(PlayerSuggestionPriority.hasPlayerAndSelectorCandidates(
                Arrays.asList(s("~"), s("123.0"), s("~ ~")), online()));
    }

    @Test void differentReplacementRangesFallBack() {
        List<Suggestion> input = Arrays.asList(s("@a"), new Suggestion(StringRange.at(8), "Alex"));
        assertSame(input, PlayerSuggestionPriority.reorder(input, "", online()));
    }

    @Test void unchangedGroupKeepsVanillaInstance() {
        List<Suggestion> input = Arrays.asList(s("Alex"), s("Bob"));
        assertSame(input, PlayerSuggestionPriority.reorder(input, "", online()));
    }
}
