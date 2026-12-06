package ddstweak.feature.silentautoeat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class AutoEatClickPermitTest {
    @Test void exactClickMayConsumePermitOnlyOnce(){
        Object player=new Object(),action=new Object();
        AutoEatClickPermit permit=new AutoEatClickPermit(player,7,12,40,action);
        assertFalse(permit.consume(new Object(),7,12,40,action));
        assertFalse(permit.consume(player,8,12,40,action));
        assertFalse(permit.consume(player,7,13,40,action));
        assertFalse(permit.consume(player,7,12,0,action));
        assertFalse(permit.consume(player,7,12,40,new Object()));
        assertTrue(permit.consume(player,7,12,40,action));
        assertFalse(permit.consume(player,7,12,40,action));
    }
}
