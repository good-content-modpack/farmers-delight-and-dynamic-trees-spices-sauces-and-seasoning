package com.goodcontent.spicesandseasoning.kettle;

/** Client gesture only. Server menu readiness and authority still own progress and supplies. */
public final class KettleStirInput {
    public static final int FREE = 0, OWNED = 1, BUSY = 2;
    private static final int ACK_TICKS = 20;
    private boolean active, acknowledged;
    private int pendingTicks;

    public boolean active() { return active; }

    public int begin(boolean ready, int ownership) {
        if (active || !ready || ownership == BUSY) return -1;
        active = true;
        acknowledged = ownership == OWNED;
        pendingTicks = 0;
        return 0;
    }

    public int tick(boolean inside, boolean ready, int ownership) {
        if (!active) return -1;
        if (!inside || !ready || ownership == BUSY || acknowledged && ownership != OWNED) return stop();
        if (ownership == OWNED) acknowledged = true;
        else if (++pendingTicks > ACK_TICKS) return stop();
        return 1;
    }

    public int stop() {
        if (!active) return -1;
        active = false;
        return 2;
    }
}
