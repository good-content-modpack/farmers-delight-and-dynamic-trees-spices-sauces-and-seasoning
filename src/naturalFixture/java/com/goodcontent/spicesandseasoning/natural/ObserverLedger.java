package com.goodcontent.spicesandseasoning.natural;

import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;

/** Nonshipping bounded, nonblocking producer queue. ROOT owns its file writer/bootstrap. */
public final class ObserverLedger {
    public static final int QUEUE_EVENTS = 4096, MAX_EVENT_BYTES = 2048;
    public static final long MAX_EVENTS = 131072, MAX_BYTES = 128L * 1024 * 1024;
    private final ArrayBlockingQueue<String> queue = new ArrayBlockingQueue<>(QUEUE_EVENTS);
    private long sequence, bytes, dropped;
    private String invalid = "";
    private boolean sealed;

    public synchronized void invalidate(String reason) {
        if (!invalid.isEmpty()) return;
        if (reason == null || reason.isBlank()) { invalid = "UNSPECIFIED_OBSERVER_FAILURE"; return; }
        invalid = reason.length() > 256 ? reason.substring(0, 256) : reason;
    }

    /** Caller supplies a newly owned JSON object, never reused after this call. No file I/O. */
    public synchronized long emit(String kind, JsonObject event) {
        if (sealed) { dropped++; invalidate("EVENT_AFTER_SEAL"); return -1; }
        if (!invalid.isEmpty()) { dropped++; return -1; }
        if (sequence >= MAX_EVENTS) { dropped++; invalidate("EVENT_LIMIT"); return -1; }
        event.addProperty("seq", sequence + 1);
        event.addProperty("kind", kind);
        String line = event.toString();
        int size = line.getBytes(StandardCharsets.UTF_8).length + 1;
        if (size > MAX_EVENT_BYTES || bytes + size > MAX_BYTES) {
            dropped++; invalidate(size > MAX_EVENT_BYTES ? "EVENT_SIZE_LIMIT" : "LOG_BYTE_LIMIT"); return -1;
        }
        if (!queue.offer(line)) { dropped++; invalidate("QUEUE_OVERFLOW"); return -1; }
        sequence++; bytes += size;
        return sequence;
    }

    /** ROOT background writer only; never block a native producer or fabricate native events. */
    public String poll() { return queue.poll(); }
    public synchronized boolean valid() { return invalid.isEmpty(); }
    public synchronized void seal() { sealed = true; }
    public synchronized JsonObject snapshot() {
        JsonObject o = new JsonObject();
        o.addProperty("events", sequence); o.addProperty("bytes", bytes);
        o.addProperty("dropped", dropped); o.addProperty("invalid", invalid);
        o.addProperty("queued", queue.size()); o.addProperty("sealed", sealed);
        o.addProperty("qualification", "RAW_OBSERVER_ONLY_NOT_NATIVE_ACCEPTANCE");
        return o;
    }
}
