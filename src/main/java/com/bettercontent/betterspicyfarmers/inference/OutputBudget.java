package com.bettercontent.betterspicyfarmers.inference;

import java.util.*;

/** Maximum possible culinary result count, not expected chance yield: byproducts cannot multiply Spice. */
public final class OutputBudget {
    public record Output(String item,int count,boolean culinary) {
        public Output { Objects.requireNonNull(item); if(count<=0) throw new IllegalArgumentException("Output count"); }
    }
    private OutputBudget() {}
    public static List<RecipeGraph.Route> routes(List<Output> outputs,List<RecipeGraph.Ingredient> inputs) {
        int max=0;
        for(Output o:outputs) if(o.culinary) max=Math.addExact(max,o.count);
        List<RecipeGraph.Route> routes=new ArrayList<>();
        for(Output o:outputs) routes.add(new RecipeGraph.Route(o.item,Math.max(1,max),o.culinary ? inputs : List.of()));
        return List.copyOf(routes);
    }
}
