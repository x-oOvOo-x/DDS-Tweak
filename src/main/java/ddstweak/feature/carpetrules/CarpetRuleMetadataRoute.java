package ddstweak.feature.carpetrules;

/**
 * Tracks the authoritative source for Carpet rule metadata.
 * 跟踪 Carpet 规则元数据的权威来源。
 */
final class CarpetRuleMetadataRoute {
    enum Source {
        UNKNOWN,
        REMOTE,
        INTEGRATED
    }

    static final class Transition {
        final Source source;
        final boolean discardRemoteAuthority;

        private Transition(Source source,boolean discardRemoteAuthority){
            this.source=source;
            this.discardRemoteAuthority=discardRemoteAuthority;
        }
    }

    private Source source=Source.UNKNOWN;

    static boolean isLocalHostConnection(boolean integratedServerAvailable,boolean memoryConnection){
        return integratedServerAvailable||memoryConnection;
    }

    Transition update(boolean localHostConnection){
        Source next=localHostConnection?Source.INTEGRATED:Source.REMOTE;
        boolean discardRemoteAuthority=next==Source.INTEGRATED&&source!=Source.INTEGRATED;
        source=next;
        return new Transition(next,discardRemoteAuthority);
    }

    void reset(){
        source=Source.UNKNOWN;
    }
}
