package ddstweak.feature.carpetrules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class CarpetRuleSyncRoutingTest {
    @Test void memoryConnectionSelectsLocalRouteBeforeIntegratedServerIsReady() {
        CarpetRuleMetadataRoute route=new CarpetRuleMetadataRoute();

        boolean localHostConnection=CarpetRuleMetadataRoute.isLocalHostConnection(false,true);
        assertTrue(localHostConnection);
        CarpetRuleMetadataRoute.Transition transition=route.update(localHostConnection);

        assertEquals(CarpetRuleMetadataRoute.Source.INTEGRATED,transition.source);
        assertTrue(transition.discardRemoteAuthority);
    }

    @Test void lanGuestSocketConnectionKeepsRemoteCdaRoute() {
        CarpetRuleMetadataRoute route=new CarpetRuleMetadataRoute();

        boolean localHostConnection=CarpetRuleMetadataRoute.isLocalHostConnection(false,false);
        assertFalse(localHostConnection);
        CarpetRuleMetadataRoute.Transition transition=route.update(localHostConnection);

        assertEquals(CarpetRuleMetadataRoute.Source.REMOTE,transition.source);
        assertFalse(transition.discardRemoteAuthority);
    }

    @Test void availableIntegratedServerAlsoConfirmsTheLocalRoute() {
        assertTrue(CarpetRuleMetadataRoute.isLocalHostConnection(true,false));
    }

    @Test void switchingToIntegratedRouteDiscardsRemoteAuthorityOnlyOnce() {
        CarpetRuleMetadataRoute route=new CarpetRuleMetadataRoute();

        assertEquals(CarpetRuleMetadataRoute.Source.REMOTE,route.update(false).source);

        CarpetRuleMetadataRoute.Transition firstLocal=route.update(true);
        assertEquals(CarpetRuleMetadataRoute.Source.INTEGRATED,firstLocal.source);
        assertTrue(firstLocal.discardRemoteAuthority);

        CarpetRuleMetadataRoute.Transition stillLocal=route.update(true);
        assertEquals(CarpetRuleMetadataRoute.Source.INTEGRATED,stillLocal.source);
        assertFalse(stillLocal.discardRemoteAuthority);

        CarpetRuleMetadataRoute.Transition remoteAgain=route.update(false);
        assertEquals(CarpetRuleMetadataRoute.Source.REMOTE,remoteAgain.source);
        assertFalse(remoteAgain.discardRemoteAuthority);
    }

    @Test void connectionResetStartsRouteDetectionFromUnknown() {
        CarpetRuleMetadataRoute route=new CarpetRuleMetadataRoute();
        route.update(true);

        route.reset();
        CarpetRuleMetadataRoute.Transition transition=route.update(false);

        assertEquals(CarpetRuleMetadataRoute.Source.REMOTE,transition.source);
        assertFalse(transition.discardRemoteAuthority);
    }
}
