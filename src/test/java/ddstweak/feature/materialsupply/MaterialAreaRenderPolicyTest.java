package ddstweak.feature.materialsupply;

import org.junit.jupiter.api.Test;
import java.util.Collections;
import static org.junit.jupiter.api.Assertions.*;

final class MaterialAreaRenderPolicyTest {
    @Test void visibilityIsIndependentOfEnabledSourcesAndWire(){
        MaterialArea a=MaterialArea.create("warehouse","minecraft:overworld",0,0,0,8,8,8);
        MaterialSourceCatalog c=new MaterialSourceCatalog();
        c.putArea(a.withEnabled(false));
        assertTrue(c.activeAreas().isEmpty());
        assertTrue(MaterialAreaRenderPolicy.shouldRender(c.areas().get(0),"minecraft:overworld"));
        assertFalse(MaterialAreaRenderPolicy.shouldRender(c.areas().get(0),"minecraft:the_nether"));
        String group=c.createGroup("group",Collections.singletonList(a.id));
        assertTrue(c.activeAreas().isEmpty());
        c.setGroupEnabled(group,true);
        assertEquals(1,c.activeAreas().size());
        MaterialSupplyProfileWire.Snapshot before=MaterialSupplyProfileWire.encode(c);
        assertEquals(1,before.regionCount);
        c.putArea(a.withVisible(false));
        assertFalse(MaterialAreaRenderPolicy.shouldRender(c.areas().get(0),"minecraft:overworld"));
        assertEquals(1,c.activeAreas().size());
        assertEquals(before.fingerprint(),MaterialSupplyProfileWire.encode(c).fingerprint());
        assertEquals(MaterialAreaRenderPolicy.colorRgb(a.id),MaterialAreaRenderPolicy.colorRgb(a.withName("renamed").id));
    }

    @Test void distanceUsesInclusiveBlockBounds(){
        MaterialArea a=MaterialArea.create("warehouse","minecraft:overworld",0,0,0,63,2,3);
        assertTrue(MaterialAreaRenderPolicy.nearby(a,63,2,3,0));
        assertTrue(MaterialAreaRenderPolicy.nearby(a,64,2,3,0));
        assertTrue(MaterialAreaRenderPolicy.nearby(a,68,2,3,4));
        assertFalse(MaterialAreaRenderPolicy.nearby(a,69,2,3,4));
    }

    @Test void legacyOversizedAreaRetainsItsOriginalRenderBounds(){
        MaterialArea a=MaterialArea.restore(java.util.UUID.randomUUID().toString(),
                "warehouse","minecraft:overworld",0,0,0,100,2,3,true,0L);
        assertFalse(a.enabled);
        assertTrue(MaterialAreaRenderPolicy.shouldRender(a,"minecraft:overworld"));
        assertTrue(MaterialAreaRenderPolicy.nearby(a,105,2,3,4));
        assertFalse(MaterialAreaRenderPolicy.nearby(a,106,2,3,4));
    }
}
