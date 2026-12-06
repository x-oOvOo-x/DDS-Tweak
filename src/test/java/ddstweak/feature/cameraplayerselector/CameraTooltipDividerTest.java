package ddstweak.feature.cameraplayerselector;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class CameraTooltipDividerTest {
    private static int width(String text){return text.length()*6;}

    @Test void titleRemainsOriginalWeightAndSingleLineHintsStayUndivided(){
        Component title=Component.literal("Alex");
        List<CameraTooltipLine> lines=List.of(CameraTooltipLine.title(title));
        assertSame(title,lines.get(0).component);
        assertFalse(lines.get(0).component.getStyle().isBold());
        List<Component> legacy=CameraTooltipDivider.legacyComponents(lines);
        assertEquals(1,legacy.size());
        assertEquals(0,CameraTooltipDivider.bodyWidth(legacy,CameraTooltipDividerTest::width));
    }

    @Test void drawnRuleUsesTheWidestBodyLineWithoutAddingATextRow(){
        Component title=Component.literal("Alex");
        Component description=Component.literal("Camera teleport");
        Component command=Component.literal("/c tp Alex with a much longer command");
        List<CameraTooltipLine> lines=List.of(
                CameraTooltipLine.title(title),CameraTooltipLine.spacer(),
                CameraTooltipLine.description(description),CameraTooltipLine.command(command));
        List<Component> legacy=CameraTooltipDivider.legacyComponents(lines);
        assertEquals(3,legacy.size());
        assertSame(title,legacy.get(0));
        assertSame(description,legacy.get(1));
        assertSame(command,legacy.get(2));
        assertEquals(width(command.getString()),CameraTooltipDivider.bodyWidth(legacy,CameraTooltipDividerTest::width));
        assertFalse(legacy.stream().anyMatch(line->line.getStyle().isUnderlined()));
    }

    @Test void legacyRuleFitsBetweenTitleAndFirstBodyLine(){
        assertEquals(30,CameraTooltipDivider.legacyTooltipHeight(3));
        assertEquals(9,CameraTooltipDivider.LEGACY_RULE_Y_OFFSET);
        assertEquals(12,CameraTooltipDivider.LEGACY_RULE_Y_OFFSET+3);
    }

    @Test void legacyTooltipPlacementMatchesVanillaEdgeAdjustment(){
        assertEquals(204,CameraTooltipDivider.legacyTooltipX(260,40,300));
        assertEquals(444,CameraTooltipDivider.legacyTooltipY(470,30,480));
        assertEquals(388,CameraTooltipDivider.legacyTooltipY(400,30,480));
    }

    @Test void shortcutsUsePaleYellowWithoutChangingOriginalText(){
        Component key=Component.literal("Alt + Left");
        Component styled=CameraTooltipDivider.shortcut(key);
        assertEquals(key.getString(),styled.getString());
        assertEquals(0xFFE29A,styled.getStyle().getColor().getValue());
        assertNull(key.getStyle().getColor());
    }
}
