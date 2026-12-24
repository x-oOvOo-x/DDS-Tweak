package ddstweak.integration.dds.schematicinventory;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LitematicaInventoryQueryProviderTest {
    @Test void prefersServuxAndFallsBackOnlyWhenVanillaBackupIsEnabled() {
        assertEquals(SchematicInventorySnapshot.Source.SERVUX,
                LitematicaInventoryQueryProvider.selectSource(true, true, true, 0));
        assertNull(LitematicaInventoryQueryProvider.selectSource(true, false, true, 4_999_999_999L));
        assertEquals(SchematicInventorySnapshot.Source.VANILLA_NBT,
                LitematicaInventoryQueryProvider.selectSource(true, false, true, 5_000_000_000L));
        assertEquals(SchematicInventorySnapshot.Source.VANILLA_NBT,
                LitematicaInventoryQueryProvider.selectSource(false, false, true, 0));
        assertNull(LitematicaInventoryQueryProvider.selectSource(false, false, false, 10_000_000_000L));
        assertNull(LitematicaInventoryQueryProvider.selectSource(true, false, false, 10_000_000_000L));
    }
}
