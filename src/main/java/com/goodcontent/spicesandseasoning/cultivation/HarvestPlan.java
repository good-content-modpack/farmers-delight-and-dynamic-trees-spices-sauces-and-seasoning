package com.goodcontent.spicesandseasoning.cultivation;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** One atomic state transition; runtime changes state before emitting any item entities. */
public record HarvestPlan(int nextAge, boolean remove, boolean leafTaken, List<Yield> yields) {
    public record Yield(String item, int count) {}

    boolean commit(BooleanSupplier transition, Consumer<Yield> emit) {
        if (yields.isEmpty() || !transition.getAsBoolean()) return false;
        yields.forEach(emit);
        return true;
    }
    public static HarvestPlan choose(PlantKind plant, int age, boolean leafTaken, boolean uproot, boolean productive) {
        if (age < 0 || age > 7) throw new IllegalArgumentException("age");
        if ((plant == PlantKind.WASABI || plant == PlantKind.MUSTARD) && age >= 3 && age < 7 && !leafTaken)
            return new HarvestPlan(age, false, true, List.of(new Yield(plant.id+"_leaves", 1)));
        if (plant == PlantKind.CHILLI && age >= 5 && age < 7)
            return new HarvestPlan(3, false, false, List.of(new Yield("green_chilli", 2)));
        if (plant == PlantKind.ONION && age >= 5 && age < 7 && uproot)
            return new HarvestPlan(0, true, false, List.of(new Yield("onion", 1)));
        if (age != 7 || !productive) return new HarvestPlan(age, false, leafTaken, List.of());
        return switch (plant) {
            case CHILLI -> new HarvestPlan(3,false,false,List.of(new Yield("chilli",3)));
            case BLACK_PEPPER -> new HarvestPlan(3,false,false,List.of(new Yield("pepper_spikes",2)));
            case WASABI -> new HarvestPlan(0,true,false,List.of(new Yield("wasabi",1),new Yield("wasabi_offset",1)));
            case HORSERADISH -> new HarvestPlan(0,true,false,List.of(new Yield("horseradish",1),new Yield("horseradish_crown",1)));
            case MUSTARD -> new HarvestPlan(0,true,false,List.of(new Yield("mustard_seeds",4)));
            case GINGER -> uproot
                ? new HarvestPlan(0,true,false,List.of(new Yield("ginger",3)))
                : new HarvestPlan(3,false,false,List.of(new Yield("ginger",1)));
            case GARLIC -> new HarvestPlan(0,true,false,List.of(new Yield("uncured_garlic",1)));
            case ONION -> new HarvestPlan(0,true,false,List.of(new Yield("onion_seeds",3)));
            case SICHUAN_PEPPER -> new HarvestPlan(3,false,false,List.of(new Yield("sichuan_pepper_fruit",3)));
        };
    }
}
