package ddstweak.feature.creativeclear;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CreativeClearSlotPolicyTest {
    @Test void armorOnlyIsProtectedByDefault(){
        for(int id=-1;id<=46;id++)assertEquals(id>=5&&id<=8,CreativeClearSlotPolicy.protectedSlot(0,id),"slot "+id);
    }

    @Test void togglesOnlySelectedStorageSlots(){
        long mask=CreativeClearSlotPolicy.toggle(0,9);
        mask=CreativeClearSlotPolicy.toggle(mask,44);
        assertTrue(CreativeClearSlotPolicy.protectedSlot(mask,9));
        assertTrue(CreativeClearSlotPolicy.protectedSlot(mask,44));
        assertFalse(CreativeClearSlotPolicy.protectedSlot(mask,10));
        assertFalse(CreativeClearSlotPolicy.protectedSlot(mask,45));
        assertEquals(mask,CreativeClearSlotPolicy.toggle(mask,5));
        assertEquals(mask,CreativeClearSlotPolicy.toggle(mask,45));
        assertEquals(0L,CreativeClearSlotPolicy.toggle(CreativeClearSlotPolicy.toggle(mask,9),44));
    }

    @Test void clearTargetsExcludeOnlyProtectedSlots(){
        long mask=CreativeClearSlotPolicy.toggle(CreativeClearSlotPolicy.toggle(0,9),44);
        int[] targets=CreativeClearSlotPolicy.clearTargets(mask);
        assertEquals(40,targets.length);
        for(int id=0;id<46;id++){
            final int slot=id;
            assertEquals(!CreativeClearSlotPolicy.protectedSlot(mask,id),
                    java.util.Arrays.stream(targets).anyMatch(i->i==slot));
        }
        assertEquals(6,CreativeClearSlotPolicy.clearTargets(-1L).length);
        assertFalse(CreativeClearSlotPolicy.customProtected(mask,5));
        assertTrue(CreativeClearSlotPolicy.customProtected(mask,9));
        assertFalse(CreativeClearSlotPolicy.customProtected(mask,45));
    }

    @Test void persistedMaskCannotExtendBeyondStorage(){
        assertEquals((1L<<36)-1,CreativeClearSlotPolicy.sanitize(-1L));
        for(int index=0;index<9;index++)assertEquals(36+index,CreativeClearSlotPolicy.hotbarMenuSlot(index));
        assertEquals(-1,CreativeClearSlotPolicy.hotbarMenuSlot(9));
    }
}
