package com.goodcontent.spicesandseasoning.data;

import java.util.Map;
import java.util.WeakHashMap;

/** A reload application is a candidate, not evidence that its resources became active. */
final class ResourceActivation<K,V> {
    private final Map<K,V> pending = new WeakHashMap<>();

    synchronized void stage(K candidate, V value) { pending.put(candidate,value); }
    synchronized V consume(K active) { return pending.remove(active); }
    synchronized void clear() { pending.clear(); }

    static boolean mayPublishRemote(boolean memoryConnection, boolean connected) {
        return connected && !memoryConnection;
    }
}
