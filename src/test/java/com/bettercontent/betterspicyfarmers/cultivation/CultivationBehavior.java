package com.bettercontent.betterspicyfarmers.cultivation;

/** Dependency-free actual-production policy tests; main can run without Forge or Gradle. */
public final class CultivationBehavior {
    private static int assertions;
    private static void require(boolean value,String message) {
        assertions++; if(!value) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        for(PlantKind plant:PlantKind.values()) {
            float t=(plant.minTemperature+plant.maxTemperature)/2;
            int l=(plant.minLight+plant.maxLight)/2;
            require(plant.physical(t,l,true,true,true),plant+" baseline");
            require(!plant.physical(plant.minTemperature-0.01f,l,true,true,true),plant+" cold");
            require(!plant.physical(plant.maxTemperature+0.01f,l,true,true,true),plant+" hot");
            require(!plant.physical(t,plant.minLight-1,true,true,true),plant+" shade");
            require(!plant.physical(t,plant.maxLight+1,true,true,true),plant+" light");
            require(plant.physical(t,l,false,true,true)==!plant.wet,plant+" water");
            require(plant.physical(t,l,true,false,true)==!plant.supported,plant+" support");
            require(plant.physical(t,l,true,true,false)==!plant.capacity,plant+" capacity");
            for(int age=0;age<=7;age++) for(boolean leaf:new boolean[]{false,true}) for(boolean uproot:new boolean[]{false,true}) {
                var first=HarvestPlan.choose(plant,age,leaf,uproot,true);
                require(first.nextAge()>=0 && first.nextAge()<=7,plant+" age range");
                for(var yield:first.yields()) require(yield.count()>0,plant+" positive yields");
                if(!first.yields().isEmpty() && !first.remove()) {
                    var second=HarvestPlan.choose(plant,first.nextAge(),first.leafTaken(),uproot,true);
                    require(second.yields().isEmpty(),plant+" no repeated unchanged-state harvest at "+age);
                }
            }
        }
        require(!PlantKind.WASABI.summer() && !PlantKind.MUSTARD.summer() && !PlantKind.GARLIC.summer(),"cool season profiles");
        require(PlantKind.SICHUAN_PEPPER.summer(),"shrub summer");
        require(HarvestPlan.choose(PlantKind.BLACK_PEPPER,7,false,false,false).yields().isEmpty(),"ground pepper unproductive");
        require(HarvestPlan.choose(PlantKind.CHILLI,5,false,false,true).yields().get(0).item().equals("green_chilli"),"green fruit distinct");
        require(HarvestPlan.choose(PlantKind.CHILLI,7,false,false,true).yields().get(0).item().equals("chilli"),"ripe fruit distinct");
        require(HarvestPlan.choose(PlantKind.ONION,5,false,true,true).yields().get(0).item().equals("onion"),"bulb before bolt");
        require(HarvestPlan.choose(PlantKind.ONION,7,false,false,true).yields().get(0).item().equals("onion_seeds"),"umbel yields seed not bulb");
        require(HarvestPlan.choose(PlantKind.GINGER,7,false,false,true).nextAge()==3,"partial rhizome retains plant");
        require(HarvestPlan.choose(PlantKind.GINGER,7,false,true,true).remove(),"full rhizome uproot");
        require(HarvestPlan.choose(PlantKind.WASABI,7,false,true,true).yields().stream().anyMatch(y->y.item().equals("wasabi_offset")),"wasabi offset");
        require(HarvestPlan.choose(PlantKind.HORSERADISH,7,false,true,true).yields().stream().anyMatch(y->y.item().equals("horseradish_crown")),"horseradish crown");
        require(HarvestPlan.choose(PlantKind.GARLIC,7,false,true,true).yields().get(0).item().equals("uncured_garlic"),"garlic must cure");
        require(HarvestPlan.choose(PlantKind.SICHUAN_PEPPER,7,false,false,true).yields().get(0).item().equals("sichuan_pepper_fruit"),"shrub fruit needs husking");
        System.out.println("cultivation production policy PASS "+assertions+" assertions");
    }
}
