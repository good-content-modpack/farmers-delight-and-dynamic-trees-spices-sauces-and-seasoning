package com.bettercontent.betterspicyfarmers.cultivation;

/** Physical cultivation profiles are independent of biome IDs and seasons. */
public enum PlantKind {
    CHILLI("chilli", "chilli_seeds", 0.7f, 2.0f, 10, 15, false, false, false, 5),
    BLACK_PEPPER("black_pepper", "pepper_berries", 0.7f, 2.0f, 6, 15, true, true, false, 7),
    WASABI("wasabi", "wasabi_offset", 0.0f, 0.8f, 0, 9, true, false, false, 12),
    HORSERADISH("horseradish", "horseradish_crown", 0.0f, 1.0f, 8, 15, false, false, false, 7),
    MUSTARD("mustard", "mustard_seeds", 0.2f, 1.0f, 10, 15, false, false, false, 5),
    GINGER("ginger", "ginger", 0.7f, 2.0f, 4, 12, true, false, true, 9),
    GARLIC("garlic", "garlic_clove", 0.2f, 1.2f, 10, 15, false, false, false, 7),
    ONION("onion", "onion_seeds", 0.2f, 1.2f, 8, 15, false, false, false, 6),
    SICHUAN_PEPPER("sichuan_pepper", "sichuan_pepper_seeds", 0.2f, 1.4f, 10, 15, false, false, false, 9);
    public final String id, propagule;
    public final float minTemperature, maxTemperature;
    public final int minLight, maxLight, tickOdds;
    public final boolean wet, supported, capacity;
    PlantKind(String id, String propagule, float minT, float maxT, int minL, int maxL,
              boolean wet, boolean supported, boolean capacity, int tickOdds) {
        this.id=id; this.propagule=propagule; this.minTemperature=minT; this.maxTemperature=maxT;
        this.minLight=minL; this.maxLight=maxL; this.wet=wet; this.supported=supported;
        this.capacity=capacity; this.tickOdds=tickOdds;
    }
    public boolean physical(float temperature, int light, boolean moisture, boolean support, boolean space) {
        return temperature >= minTemperature && temperature <= maxTemperature && light >= minLight
            && light <= maxLight && (!wet || moisture) && (!supported || support) && (!capacity || space);
    }
    public boolean summer() { return this != WASABI && this != MUSTARD && this != GARLIC; }
}
