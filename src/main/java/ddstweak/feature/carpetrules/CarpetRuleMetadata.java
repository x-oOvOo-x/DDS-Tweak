package ddstweak.feature.carpetrules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Optional display hints, never used to infer which server rules exist or
 * to authorize a write. Categories may contain multiple original Carpet tags.
 */
public final class CarpetRuleMetadata {
    private final Map<CarpetRuleCatalog.RuleKey, Description> descriptions = new LinkedHashMap<>();
    private final Map<CarpetRuleCatalog.RuleKey, java.util.List<String>> suggestions = new LinkedHashMap<>();

    public void put(CarpetRuleCatalog.RuleKey key, Description description) {
        descriptions.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(description, "description"));
    }

    public Description find(CarpetRuleCatalog.RuleKey key) { return descriptions.get(key); }

    /** Local UI hints only; never creates rules or authorizes a server write. */
    public void putSuggestions(CarpetRuleCatalog.RuleKey key,Collection<?> values){
        if(key==null||values==null||values.isEmpty()||values.size()>16)return;
        java.util.List<String> checked=new ArrayList<>(values.size());
        for(Object value:values){
            if(!(value instanceof String))return;
            String text=(String)value;
            if(text.isEmpty()||text.length()>80||text.indexOf('\n')>=0
                    ||text.indexOf('\r')>=0||checked.contains(text))return;
            checked.add(text);
        }
        suggestions.put(key,Collections.unmodifiableList(checked));
    }

    public java.util.List<String> suggestions(CarpetRuleCatalog.RuleKey key){
        return suggestions.getOrDefault(key,Collections.emptyList());
    }

    public static final class Description {
        private final String displayName;
        private final String detail;
        private final Set<String> categories;
        private final String source;

        public Description(String displayName, String detail, Collection<String> categories, String source) {
            this.displayName = Objects.requireNonNull(displayName, "displayName");
            this.detail = Objects.requireNonNull(detail, "detail");
            this.source = Objects.requireNonNull(source, "source");
            Set<String> values = new LinkedHashSet<>();
            if (categories != null) for (String category : categories)
                if (category != null && !category.trim().isEmpty()) values.add(category);
            this.categories = Collections.unmodifiableSet(values);
        }

        public String displayName() { return displayName; }
        public String detail() { return detail; }
        public Set<String> categories() { return categories; }
        public String source() { return source; }
    }
}
