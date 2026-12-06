package ddstweak.feature.litematicareplace;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class FillFeedbackWindowTest {
    @Test
    void matchesActualVanillaFailureEnvelope() {
        var failed = Component.translatable("commands.fill.failed");
        var wrapped = Component.empty().append(failed).withStyle(ChatFormatting.RED);
        assertEquals("commands.fill.failed", FillFeedbackWindow.responseKey(failed));
        assertEquals("commands.fill.failed", FillFeedbackWindow.responseKey(wrapped));

        var window = new FillFeedbackWindow(false);
        window.sent(1);
        assertTrue(window.receive(FillFeedbackWindow.responseKey(wrapped), 2));
        window.finish();
    }

    @Test
    void rejectsMixedTextAndOtherErrors() {
        var failed = Component.translatable("commands.fill.failed");
        assertEquals("", FillFeedbackWindow.responseKey(Component.literal("prefix").append(failed)));
        assertEquals("", FillFeedbackWindow.responseKey(Component.empty().append(failed).append("suffix")));
        assertEquals("", FillFeedbackWindow.responseKey(Component.empty().append(failed.copy().append("suffix"))));
        assertEquals("", FillFeedbackWindow.responseKey(Component.translatable("commands.fill.failed", 1)));
        assertEquals("", FillFeedbackWindow.responseKey(Component.literal("没有方块被填充")));
        assertEquals("", FillFeedbackWindow.responseKey(Component.empty()
                .append(Component.translatable("commands.fill.toobig", 1, 2)).withStyle(ChatFormatting.RED)));
        assertEquals("commands.fill.success", FillFeedbackWindow.responseKey(Component.translatable("commands.fill.success", 1)));
        assertEquals("", FillFeedbackWindow.responseKey(Component.translatable("commands.fill.success")));
        assertEquals("", FillFeedbackWindow.responseKey(Component.translatable("commands.fill.success", 1, 2)));
        assertEquals("", FillFeedbackWindow.responseKey(Component.translatable("commands.fill.success", 1).append("suffix")));
    }

    @Test
    void onlyConsumesExactNoMatchWithinSentBudget() {
        var window = new FillFeedbackWindow(false);
        assertFalse(window.receive("commands.fill.failed", 0));
        window.sent(1);
        window.sent(2);
        assertFalse(window.receive("commands.fill.toobig", 3));
        assertFalse(window.receive("commands.fill.success", 4));
        assertTrue(window.receive("commands.fill.failed", 5));
        assertFalse(window.receive("commands.fill.failed", 6));
        window.finish();
        assertTrue(window.readyToClose(6));
    }

    @Test
    void nativeFeedbackPreferenceHidesOnlyTrackedSuccessAndNoMatch() {
        var window = new FillFeedbackWindow(true);
        assertFalse(window.receive("commands.fill.success", 0));
        window.sent(1);
        window.sent(2);
        assertFalse(window.receive("commands.fill.toobig", 3));
        assertTrue(window.receive("commands.fill.success", 4));
        assertTrue(window.receive("commands.fill.failed", 5));
        assertFalse(window.receive("commands.fill.success", 6));
        assertEquals(1, window.successCount());
        assertEquals(1, window.noMatchCount());
        window.finish();
        assertTrue(window.readyToClose(6));
    }

    @Test
    void successHidingFailsOpenOnTimeoutOrInterference() {
        var window = new FillFeedbackWindow(true);
        window.sent(1);
        assertFalse(window.receive("commands.fill.success", 1 + FillFeedbackWindow.WINDOW_NANOS));
        window.sent(2 + FillFeedbackWindow.WINDOW_NANOS);
        window.invalidate();
        assertFalse(window.receive("commands.fill.success", 3 + FillFeedbackWindow.WINDOW_NANOS));
    }

    @Test
    void completedWindowStillAcceptsPendingRepliesButDoesNotGenerateSummary() {
        var window = new FillFeedbackWindow(false);
        window.sent(1);
        window.sent(2);
        window.receive("commands.fill.failed", 3);
        window.finish();
        assertFalse(window.readyToClose(3));
        assertTrue(window.receive("commands.fill.failed", 4));
        assertTrue(window.readyToClose(4));
        assertEquals(2, window.noMatchCount());
    }

    @Test
    void delayedAndInterferingFeedbackFailsOpen() {
        var window = new FillFeedbackWindow(false);
        window.sent(1);
        assertFalse(window.receive("commands.fill.failed", 1 + FillFeedbackWindow.WINDOW_NANOS));
        window.sent(2 + FillFeedbackWindow.WINDOW_NANOS);
        assertTrue(window.receive("commands.fill.failed", 3 + FillFeedbackWindow.WINDOW_NANOS));
        window.finish();
        var interference = new FillFeedbackWindow(false);
        interference.sent(1);
        interference.invalidate();
        interference.sent(2);
        assertFalse(interference.receive("commands.fill.failed", 3));
        interference.finish();
        assertTrue(interference.readyToClose(3));
    }
}
