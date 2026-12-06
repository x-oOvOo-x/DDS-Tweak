package ddstweak.feature.carpetrules;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

final class CarpetIntegratedRulesCompatibilityTest {
    private static final class LegacyParsedRule {
        public final String name;
        public final String defaultAsString;
        public final List<String> options;
        private final String value;

        LegacyParsedRule(String name,String value,String defaultValue,List<String> options){
            this.name=name;
            this.value=value;
            this.defaultAsString=defaultValue;
            this.options=options;
        }

        public String getAsString(){return value;}
    }

    private static final class LegacySettingsManager {
        private final String identifier;
        private final Collection<LegacyParsedRule> rules;

        LegacySettingsManager(String identifier,LegacyParsedRule... rules){
            this.identifier=identifier;
            this.rules=Arrays.asList(rules);
        }

        public Collection<LegacyParsedRule> getRules(){return rules;}
    }

    private static final class LegacyPublicApiManager {
        private final Collection<LegacyParsedRule> rules;
        LegacyPublicApiManager(LegacyParsedRule... rules){
            this.rules=Arrays.asList(rules);
        }
        public String getIdentifier(){return "legacy-public"; }
        public Collection<LegacyParsedRule> getRules(){return rules;}
    }

    private static final class EarlyModernServer {
        public static Object settingsManager;
        public static List<Object> extensions=Collections.emptyList();
        public static void forEachManager(java.util.function.Consumer<Object> callback){
            // An early initialization call can see no registered managers.
        }
    }

    private static final class LegacyExtension {
        private final Object manager;
        LegacyExtension(Object manager){this.manager=manager;}
        public Object customSettingsManager(){return manager;}
    }

    private static final class LegacyCarpetServer {
        public static Object settingsManager;
        public static List<Object> extensions=Collections.emptyList();
    }

    @Test void readsLegacyParsedRuleFieldsAndFormattedValues() throws Exception {
        LegacySettingsManager manager=new LegacySettingsManager("carpet",
                new LegacyParsedRule("commandPlayer","ops","ops",
                        Arrays.asList("ops","true","false")));

        CarpetIntegratedRules.ManagerSnapshot snapshot=
                CarpetIntegratedRules.readManager(manager,null);

        assertEquals(1,snapshot.rules.size());
        CarpetRuleCatalog.RemoteRule rule=snapshot.rules.get(0);
        CarpetRuleCatalog.RuleKey key=new CarpetRuleCatalog.RuleKey("carpet","commandPlayer");
        assertEquals(key,rule.key());
        assertEquals("ops",rule.value());
        assertEquals("ops",snapshot.definitionDefaults.get(key));
        assertEquals(Arrays.asList("ops","true","false"),snapshot.suggestions.get(key));
    }

    @Test void supportsLegacyPublicIdentifierAccessorWithoutPrivateField() throws Exception {
        LegacyPublicApiManager manager=new LegacyPublicApiManager(
                new LegacyParsedRule("commandPlayer","ops","ops",Collections.emptyList()));
        CarpetIntegratedRules.ManagerSnapshot result=
                CarpetIntegratedRules.readManager(manager,null);
        assertEquals(1,result.rules.size());
        assertEquals("legacy-public",result.rules.get(0).key().manager());
    }

    @Test void modernRegistryNotYetPopulatedFallsBackToRegisteredCore() throws Exception {
        EarlyModernServer.settingsManager=new LegacySettingsManager("carpet",
                new LegacyParsedRule("commandPlayer","ops","ops",Collections.emptyList()));
        List<Object> managers=CarpetIntegratedRules.registeredManagers(EarlyModernServer.class);
        assertEquals(1,managers.size());
        assertEquals(1,CarpetIntegratedRules.readManager(managers.get(0),null).rules.size());
    }

    @Test void enumeratesLegacyCoreAndExtensionSettingsManagers() throws Exception {
        LegacyCarpetServer.settingsManager=new LegacySettingsManager("carpet",
                new LegacyParsedRule("sharedRule","core-value","core-default",
                        Arrays.asList("core-one","core-two")));
        LegacyCarpetServer.extensions=Collections.<Object>singletonList(
                new LegacyExtension(new LegacySettingsManager("carpet-extra",
                        new LegacyParsedRule("sharedRule","addon-value","addon-default",
                                Arrays.asList("addon-one","addon-two")))));

        List<Object> managers=CarpetIntegratedRules.registeredManagers(LegacyCarpetServer.class);

        assertEquals(2,managers.size());
        CarpetIntegratedRules.ManagerSnapshot core=
                CarpetIntegratedRules.readManager(managers.get(0),null);
        CarpetIntegratedRules.ManagerSnapshot extension=
                CarpetIntegratedRules.readManager(managers.get(1),null);
        CarpetRuleCatalog.RuleKey coreKey=new CarpetRuleCatalog.RuleKey("carpet","sharedRule");
        CarpetRuleCatalog.RuleKey extensionKey=
                new CarpetRuleCatalog.RuleKey("carpet-extra","sharedRule");

        assertNotEquals(coreKey,extensionKey);
        assertEquals("core-value",core.rules.get(0).value());
        assertEquals("core-default",core.definitionDefaults.get(coreKey));
        assertEquals(Arrays.asList("core-one","core-two"),core.suggestions.get(coreKey));
        assertEquals("addon-value",extension.rules.get(0).value());
        assertEquals("addon-default",extension.definitionDefaults.get(extensionKey));
        assertEquals(Arrays.asList("addon-one","addon-two"),extension.suggestions.get(extensionKey));
    }
}
