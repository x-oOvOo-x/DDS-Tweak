package ddstweak.feature.carpetrules;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

final class CarpetRuleLocalSuggestionsTest {
    private static CarpetRuleCatalog.RuleKey key(){
        return new CarpetRuleCatalog.RuleKey("cda","explosionNoBlockDamage");
    }

    @Test void holdsOnlyValidatedChoicesWithoutInventingOptions(){
        CarpetRuleMetadata metadata=new CarpetRuleMetadata();
        List<String> values=Arrays.asList("none","all","creeper","tnt");
        metadata.putSuggestions(key(),values);
        assertEquals(values,metadata.suggestions(key()));
        assertEquals(Collections.emptyList(),
                metadata.suggestions(new CarpetRuleCatalog.RuleKey("carpet","other")));
        assertThrows(UnsupportedOperationException.class,
                ()->metadata.suggestions(key()).add("bogus"));
    }

    @Test void rejectsAmbiguousOrMalformedChoices(){
        CarpetRuleMetadata metadata=new CarpetRuleMetadata();
        metadata.putSuggestions(key(),Arrays.asList("none","none"));
        assertTrue(metadata.suggestions(key()).isEmpty());
        metadata.putSuggestions(key(),Arrays.asList("none",""));
        assertTrue(metadata.suggestions(key()).isEmpty());
        metadata.putSuggestions(key(),Arrays.asList("none","bad\nvalue"));
        assertTrue(metadata.suggestions(key()).isEmpty());
        metadata.putSuggestions(key(),Collections.nCopies(17,"none"));
        assertTrue(metadata.suggestions(key()).isEmpty());
    }
}
