package ddstweak.feature.carpetrules;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

final class CarpetRuleCacheBehaviorTest {
    private static CarpetRuleCatalog.RemoteRule rule(String name,String value){
        return new CarpetRuleCatalog.RemoteRule(
                new CarpetRuleCatalog.RuleKey("carpet",name),value,true);
    }

    @Test void catalogueDoesNotRebuildForUnchangedPollingValues(){
        CarpetRuleCatalog catalog=new CarpetRuleCatalog();
        Object session=new Object();
        catalog.connect(session);
        assertTrue(catalog.replace(session,Collections.singletonList(rule("one","false"))));
        long contentRevision=catalog.revision(),identities=catalog.identityRevision();
        java.util.List<CarpetRuleCatalog.RemoteRule> snapshot=catalog.snapshot();
        assertSame(snapshot,catalog.snapshot());

        assertTrue(catalog.update(session,rule("one","false")));
        assertEquals(contentRevision,catalog.revision());
        assertEquals(identities,catalog.identityRevision());
        assertSame(snapshot,catalog.snapshot());

        assertTrue(catalog.update(session,rule("one","true")));
        assertTrue(catalog.revision()>contentRevision);
        assertEquals(identities,catalog.identityRevision());
        assertNotSame(snapshot,catalog.snapshot());
        assertEquals("false",snapshot.get(0).value());
        assertEquals("true",catalog.snapshot().get(0).value());

        long changed=catalog.identityRevision();
        assertTrue(catalog.update(session,rule("added","x")));
        assertTrue(catalog.identityRevision()>changed);
        long latest=catalog.revision();
        assertFalse(catalog.update(new Object(),rule("added","y")));
        assertEquals(latest,catalog.revision());
        catalog.disconnect();
        assertFalse(catalog.isReady());
        assertTrue(catalog.snapshot().isEmpty());
    }

    @Test void identicalIntegratedMetadataDoesNotRequireAUiRebuild(){
        CarpetRuleCatalog.RuleKey key=rule("one","false").key();
        CarpetRuleMultiValue original=new CarpetRuleMultiValue(
                Arrays.asList("none","all","creeper"),"none","all");
        CarpetRuleMultiValue cloned=new CarpetRuleMultiValue(
                Arrays.asList("none","all","creeper"),"none","all");
        assertEquals(original,cloned);
        assertEquals(original.hashCode(),cloned.hashCode());

        CarpetIntegratedRules.Snapshot first=snapshot(key,"false","cda",original);
        CarpetIntegratedRules.Snapshot polling=snapshot(key,"true","cda",cloned);
        assertTrue(first.sameMetadata(polling),
                "Live rule values are tracked by the catalog, not the metadata revision");
        assertFalse(first.sameMetadata(snapshot(key,"true","different-owner",cloned)));
        assertFalse(first.sameMetadata(snapshot(key,"true","cda",
                new CarpetRuleMultiValue(Arrays.asList("none","all","tnt"),"none","all"))));
    }

    private static CarpetIntegratedRules.Snapshot snapshot(
            CarpetRuleCatalog.RuleKey key,String value,String owner,CarpetRuleMultiValue multi){
        return new CarpetIntegratedRules.Snapshot(
                Collections.singletonList(rule("one",value)),
                Collections.singletonMap(key,owner),
                Collections.singleton(key),true,
                Collections.singleton("carpet"),
                Collections.singletonMap(key,"false"),42,
                Collections.singletonMap(key,Arrays.asList("none","all","creeper")),
                Collections.singletonMap(key,"none"),
                Collections.singletonMap(key,multi));
    }

    @Test void metadataRetriesWithCappedDelayAndDetectsLateLanguageOrRuleChanges(){
        CarpetRuleMetadataRefresh policy=new CarpetRuleMetadataRefresh();
        long sec=TimeUnit.SECONDS.toNanos(1);
        assertTrue(policy.due(7,"zh_cn",0));
        policy.checked(7,"zh_cn",0,false);
        assertFalse(policy.due(7,"zh_cn",4*sec));
        assertTrue(policy.due(7,"zh_cn",5*sec));

        policy.checked(7,"zh_cn",5*sec,false);
        assertFalse(policy.due(7,"zh_cn",14*sec));
        assertTrue(policy.due(7,"zh_cn",15*sec));
        policy.checked(7,"zh_cn",15*sec,false);
        policy.checked(7,"zh_cn",35*sec,false);
        policy.checked(7,"zh_cn",75*sec,false);
        assertFalse(policy.due(7,"zh_cn",134*sec));
        assertTrue(policy.due(7,"zh_cn",135*sec));
        policy.checked(7,"zh_cn",135*sec,false);
        assertFalse(policy.due(7,"zh_cn",194*sec));
        assertTrue(policy.due(7,"zh_cn",195*sec),
                "Missing late translations must never become permanently stale");

        assertTrue(policy.due(8,"zh_cn",136*sec),
                "A new rule identity bypasses the backoff");
        policy.checked(8,"zh_cn",136*sec,false);
        assertTrue(policy.due(8,"en_us",137*sec),
                "Language changes also bypass the backoff");
        policy.checked(8,"en_us",137*sec,true);
        assertFalse(policy.due(8,"en_us",141*sec));
        assertTrue(policy.due(8,"en_us",142*sec));
    }
}
