package com.goodcontent.spicesandseasoning.cultivation;

/** Conservative daytime exposure estimate while the protochunk has no initialized light. */
final class WildSpiceShelter {
    private WildSpiceShelter() {}
    static int estimate(int leaves, boolean solidCover) {
        if (solidCover) return 7; // Sheltered site, not a lighting calculation or a live growth override.
        return Math.max(7,15-Math.min(4,Math.max(0,leaves))*3);
    }
}
