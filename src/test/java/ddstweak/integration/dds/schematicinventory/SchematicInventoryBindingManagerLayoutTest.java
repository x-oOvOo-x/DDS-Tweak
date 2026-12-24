package ddstweak.integration.dds.schematicinventory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SchematicInventoryBindingManagerLayoutTest {
    private static int value(Object target, String field) throws Exception {
        Field value = target.getClass().getField(field);
        return value.getInt(target);
    }

    @Test void twoPanelsAndBothListsFitInsideTheDtVirtualCanvas() throws Exception {
        Class<?> type = Class.forName(
                "ddstweak.integration.dds.schematicinventory.SchematicInventoryBindingManagerLayout");
        Method factory = type.getMethod("of", int.class, int.class);
        Object layout = factory.invoke(null, 960, 540);

        assertEquals(960, value(layout, "width"));
        assertEquals(540, value(layout, "height"));
        assertEquals(14, value(layout, "leftX"));
        assertEquals(300, value(layout, "leftWidth"));
        assertEquals(322, value(layout, "rightX"));
        assertEquals(624, value(layout, "rightWidth"));
        assertEquals(58, value(layout, "panelY"));
        assertEquals(416, value(layout, "panelHeight"));
        assertEquals(46, value(layout, "headerRuleY"));
        assertEquals(86, value(layout, "panelHeaderRuleY"));
        assertEquals(96, value(layout, "placementListY"));
        assertEquals(364, value(layout, "placementListHeight"));
        assertEquals(96, value(layout, "modeY"));
        assertEquals(70, value(layout, "descriptionY"));
        assertEquals(596, value(layout, "descriptionWidth"));
        assertEquals(250, value(layout, "descriptionDetailWidth"));
        assertEquals(136, value(layout, "areaTitleY"));
        assertEquals(154, value(layout, "areaListRuleY"));
        assertEquals(160, value(layout, "matchResultY"));
        assertEquals(336, value(layout, "areaListX"));
        assertEquals(596, value(layout, "areaListWidth"));
        assertEquals(160, value(layout, "areaListY"));
        assertEquals(300, value(layout, "areaListHeight"));
        assertEquals(498, value(layout, "footerY"));
        assertEquals(14, value(layout, "footerTextX"));
        assertEquals(640, value(layout, "footerTextWidth"));
        assertEquals(740, value(layout, "applyX"));
        assertEquals(100, value(layout, "applyWidth"));
        assertEquals(846, value(layout, "cancelX"));
        assertEquals(100, value(layout, "cancelWidth"));
        assertEquals(20, value(layout, "footerButtonHeight"));
        assertTrue(value(layout, "modeX") + 2 * (value(layout, "modeButtonWidth") + value(layout, "modeGap"))
                + value(layout, "modeButtonWidth") <= value(layout, "rightX") + value(layout, "rightWidth") - 14);
        assertEquals(value(layout, "applyWidth"), value(layout, "cancelWidth"));
        assertEquals(6, value(layout, "cancelX") - value(layout, "applyX") - value(layout, "applyWidth"));
        assertTrue(value(layout, "applyX") + value(layout, "applyWidth") <= value(layout, "cancelX"));
        assertTrue(value(layout, "footerTextX") + value(layout, "footerTextWidth") < value(layout, "applyX"));
        assertTrue(value(layout, "cancelX") + value(layout, "cancelWidth") <= 946);

        assertTrue(value(layout, "leftX") + value(layout, "leftWidth") < value(layout, "rightX"));
        assertTrue(value(layout, "rightX") + value(layout, "rightWidth") <= 946);
        assertEquals(460, value(layout, "placementListY") + value(layout, "placementListHeight"));
        assertEquals(460, value(layout, "areaListY") + value(layout, "areaListHeight"));
        assertTrue(value(layout, "areaListY") + value(layout, "areaListHeight")
                <= value(layout, "panelY") + value(layout, "panelHeight") - 14);
        assertTrue(value(layout, "placementListY") > value(layout, "panelHeaderRuleY"));
        assertTrue(value(layout, "modeY") > value(layout, "panelHeaderRuleY"));
        assertEquals(value(layout, "descriptionX"), value(layout, "areaListX"));
        assertEquals(value(layout, "areaListRuleY") + 6, value(layout, "areaListY"));
        assertTrue(value(layout, "areaListY") > value(layout, "areaTitleY"));
        assertEquals(value(layout, "placementListY"), value(layout, "modeY"));
        assertTrue(value(layout, "areaTitleY") < value(layout, "areaListRuleY"));
        assertTrue(value(layout, "areaListRuleY") < value(layout, "areaListY"));
        assertTrue(value(layout, "footerY") > value(layout, "panelY") + value(layout, "panelHeight"));
    }
}
