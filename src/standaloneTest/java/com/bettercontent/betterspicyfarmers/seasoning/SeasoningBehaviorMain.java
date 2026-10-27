package com.bettercontent.betterspicyfarmers.seasoning;

import com.bettercontent.betterspicyfarmers.inference.RecipeGraph;
import com.bettercontent.betterspicyfarmers.integration.diet.SpiceResult;
import java.util.*;

/** Runs the actual dependency-free production algorithms, not a Python reimplementation. */
public final class SeasoningBehaviorMain {
    private static int assertions;
    private static void check(boolean test,String message) { assertions++; if(!test) throw new AssertionError(message); }
    private static void close(double expected,double actual,String message) { check(Math.abs(expected-actual)<1e-10,message+": "+actual); }
    private static void invalid(Runnable action) { boolean rejected=false; try { action.run(); } catch(IllegalArgumentException|ArithmeticException good) { rejected=true; } check(rejected,"invalid input rejected"); }
    private static RecipeGraph.Ingredient ingredient(String... alternatives) { return new RecipeGraph.Ingredient(List.of(alternatives),1); }
    private static RecipeGraph.Route recipe(String out,int yield,RecipeGraph.Ingredient... in) { return new RecipeGraph.Route(out,yield,List.of(in)); }
    public static void runAll() {
        assertions=0;
        var known=Set.of("chilli_sauce","garlic_sauce","mustard_sauce");
        SeasoningDose dose=SeasoningDose.EMPTY;
        for(int i=0;i<5;i++) dose=dose.add(i%2==0?"chilli_sauce":"garlic_sauce",50,known::contains);
        check(dose.totalMb()==250,"five exact doses"); close(.64,dose.units(id -> id.equals("chilli_sauce")?.004:.0004),"mixed exact potency");
        final SeasoningDose full=dose;
        invalid(() -> full.add("mustard_sauce",50,known::contains));
        invalid(() -> SeasoningDose.EMPTY.add("unknown",50,known::contains));
        invalid(() -> SeasoningDose.EMPTY.add("chilli_sauce",49,known::contains));
        invalid(() -> new SeasoningDose(Map.of("chilli_sauce",-50)));
        invalid(() -> new SeasoningDose(Map.of("chilli_sauce",251)));
        invalid(() -> new SeasoningDose(Map.of("../../bad",1)));
        invalid(() -> full.units(id -> Double.NaN));
        invalid(() -> full.units(id -> -1));
        // Every split of a dose over native serving counts conserves integer volume exactly.
        for(int total=1;total<=250;total++) for(int portions=1;portions<=64;portions++) {
            PortionLedger ledger=new PortionLedger(portions,new SeasoningDose(Map.of("chilli_sauce",total)));
            int accounted=0;
            for(int p=portions;p>0;p--) {
                int share=ledger.next().totalMb(); accounted+=share;
                check(share>=0 && share<=250,"portion bounded");
                var remainder=ledger.consume(); check(remainder.isEmpty()==(p==1),"exact final removal");
                if(remainder.isPresent()) ledger=remainder.get();
            }
            check(accounted==total,"partial serving conservation "+total+"/"+portions);
        }
        PortionLedger mixed=new PortionLedger(7,full); Map<String,Integer> consumed=new TreeMap<>();
        while(true) {
            mixed.next().millibuckets().forEach((id,mb) -> consumed.merge(id,mb,Integer::sum));
            var next=mixed.consume(); if(next.isEmpty()) break; mixed=next.get();
        }
        check(consumed.equals(full.millibuckets()),"mixed last serving has exact remainders");
        invalid(() -> new PortionLedger(0,full)); invalid(() -> new PortionLedger(65,full));
        Map<String,Double> roots=Map.of("chilli",1D,"garlic",.1D);
        List<RecipeGraph.Route> routes=new ArrayList<>(List.of(
                recipe("chopped",2,ingredient("chilli")), recipe("chilli",1,ingredient("chopped"),ingredient("chopped")),
                recipe("stew",4,ingredient("chilli"),ingredient("garlic")),
                recipe("ambiguous",1,ingredient("chilli","plain")),
                recipe("alternate",1,ingredient("chilli")),recipe("alternate",1,ingredient("plain")),
                recipe("cycle_a",1,ingredient("cycle_b")),recipe("cycle_b",1,ingredient("cycle_a")),
                recipe("amplifying_a",1,ingredient("amplifying_b"),ingredient("chilli")),recipe("amplifying_b",1,ingredient("amplifying_a")),
                recipe("derived",2,ingredient("chopped"),ingredient("garlic")),
                recipe("weighted",4,new RecipeGraph.Ingredient(List.of("garlic"),3),ingredient("chilli")),
                recipe("uncertain",1,new RecipeGraph.Ingredient(List.of(),1))));
        var outputs=List.of(new com.bettercontent.betterspicyfarmers.inference.OutputBudget.Output("cut_a",2,true),
                new com.bettercontent.betterspicyfarmers.inference.OutputBudget.Output("cut_b",1,true),
                new com.bettercontent.betterspicyfarmers.inference.OutputBudget.Output("propagation",3,false));
        routes.addAll(com.bettercontent.betterspicyfarmers.inference.OutputBudget.routes(outputs,List.of(ingredient("chilli"))));
        Map<String,Double> result=RecipeGraph.resolve(roots,routes);
        close(1D/3D,result.get("cut_a"),"maximum chance/byproduct budget outputA");
        close(1D/3D,result.get("cut_b"),"maximum chance/byproduct budget outputB");
        close(0,result.get("propagation"),"nonculinary byproduct never becomes spicy");
        close(1,result.get("cut_a")*2+result.get("cut_b"),"all simultaneous culinary outputs conserve sum");
        close(1,result.get("chilli"),"canonical reversible root anchored"); close(.5,result.get("chopped"),"output yield");
        close(.275,result.get("stew"),"weighted root sum/yield"); close(.3,result.get("derived"),"derived chain");
        close(.325,result.get("weighted"),"ingredient count");
        for(String id:List.of("ambiguous","alternate","cycle_a","cycle_b","amplifying_a","amplifying_b","uncertain")) close(0,result.get(id),"conservative "+id);
        for(int seed=0;seed<100;seed++) { Collections.shuffle(routes,new Random(seed)); check(result.equals(RecipeGraph.resolve(roots,routes)),"deterministic recipe order"); }
        var reload=RecipeGraph.resolve(Map.of("chilli",2D,"garlic",.1D),routes); close(1,reload.get("chopped"),"potency reload recomputes");
        close(.5,result.get("chopped"),"old snapshot immutable");
        routes.add(recipe("chopped",2,ingredient("plain")));
        close(0,RecipeGraph.resolve(roots,routes).get("chopped"),"new plain alternate route invalidates");
        invalid(() -> RecipeGraph.resolve(Map.of("bad",Double.POSITIVE_INFINITY),List.of()));
        invalid(() -> recipe("bad",0,ingredient("chilli")));
        Map<String,Float> original=new HashMap<>(Map.of("grain",.37F,"fruit",.19F,"spice",.77F));
        var decorated=SpiceResult.decorate(original,"spice"::equals,"spice",2,true);
        check(decorated.get("grain").equals(.37F) && decorated.get("fruit").equals(.19F),"already grouped nonSpice untouched");
        check(decorated.get("spice").equals(.4F),"one .2/unit award");
        check(decorated.equals(SpiceResult.decorate(decorated,"spice"::equals,"spice",2,true)),"idempotent no double award");
        check(original.get("spice").equals(.77F),"caller not mutated");
        check(!SpiceResult.decorate(original,"spice"::equals,"spice",2,false).containsKey("spice"),"creative spectator excluded");
        check(!SpiceResult.decorate(original,"spice"::equals,"spice",0,true).containsKey("spice"),"plain route no spice");
        System.out.println("Seasoning production behavioral suite PASS assertions="+assertions);
    }
    public static void main(String[] args) { runAll(); }
}
