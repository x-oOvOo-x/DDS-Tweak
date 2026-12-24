package ddstweak.feature.materialsupply;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Per-item adaptive refill history. Interleaving other materials must not reset
 * the ramp for a material that the printer repeatedly consumes.
 */
final class SmartRefillTracker {
    private static final int MAX_ITEMS=128;
    private static final long REFILL_WINDOW_NANOS=15_000_000_000L;

    private final LinkedHashMap<String,State> states=new LinkedHashMap<>(16,0.75f,true);

    int nextCount(String itemId,long now,int limit){
        State state=states.get(itemId);
        boolean recent=state!=null&&now-state.lastSuccessNanos>=0
                &&now-state.lastSuccessNanos<=REFILL_WINDOW_NANOS;
        int step=recent?Math.min(3,state.consecutiveRefills+1):0;
        return Math.min(Math.max(1,limit),8<<step);
    }

    void recordSuccess(String itemId,long now){
        if(itemId==null||itemId.isEmpty())return;
        State previous=states.get(itemId);
        int consecutive=previous!=null&&now-previous.lastSuccessNanos>=0
                &&now-previous.lastSuccessNanos<=REFILL_WINDOW_NANOS
                ?Math.min(3,previous.consecutiveRefills+1):0;
        states.put(itemId,new State(now,consecutive));
        while(states.size()>MAX_ITEMS){
            String eldest=states.keySet().iterator().next();
            states.remove(eldest);
        }
    }

    void clear(){states.clear();}

    private static final class State {
        final long lastSuccessNanos;
        final int consecutiveRefills;
        State(long lastSuccessNanos,int consecutiveRefills){
            this.lastSuccessNanos=lastSuccessNanos;
            this.consecutiveRefills=consecutiveRefills;
        }
    }
}
