package ddstweak.feature.carpetrules;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

final class CarpetRuleDefaultShortcutTest {
    @Test void requiresSavedDefaultAndPermission(){
        assertEquals(CarpetRuleDefaultShortcut.Result.REMOVE,
                CarpetRuleDefaultShortcut.evaluate(1,true));
        assertEquals(CarpetRuleDefaultShortcut.Result.UNAVAILABLE,
                CarpetRuleDefaultShortcut.evaluate(1,false));
        for(boolean permission:new boolean[]{true,false}){
            assertEquals(CarpetRuleDefaultShortcut.Result.NOT_SAVED,
                    CarpetRuleDefaultShortcut.evaluate(2,permission));
            for(int state:new int[]{-1,0,3})
                assertEquals(CarpetRuleDefaultShortcut.Result.UNKNOWN,
                        CarpetRuleDefaultShortcut.evaluate(state,permission));
        }
    }
}
