package ddstweak.feature.carpetrules;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

/** Low-frequency metadata recovery without tying scans to every render frame. */
final class CarpetRuleMetadataRefresh {
    private static final long FIRST_NS=TimeUnit.SECONDS.toNanos(5);
    private static final long MAX_NS=TimeUnit.SECONDS.toNanos(60);
    private long nextNs=Long.MIN_VALUE;
    private long identityRevision=Long.MIN_VALUE;
    private String language;
    private int unchangedChecks;

    boolean due(long identities,String locale,long nowNs){
        return identities!=identityRevision||!Objects.equals(locale,language)||nowNs>=nextNs;
    }

    /** Keep richer metadata until new content is at least as complete.
     * Explicit language changes must not reuse translations from the old locale.
     */
    static boolean accept(String oldLanguage,String newLanguage,
                          int previousCoverage,int currentCoverage){
        return !Objects.equals(oldLanguage,newLanguage)||currentCoverage>=previousCoverage;
    }

    void checked(long identities,String locale,long nowNs,boolean coverageImproved){
        boolean different=identities!=identityRevision||!Objects.equals(locale,language);
        unchangedChecks=different||coverageImproved?0:Math.min(4,unchangedChecks+1);
        identityRevision=identities;
        language=locale;
        nextNs=nowNs+Math.min(MAX_NS,FIRST_NS<<unchangedChecks);
    }
}
