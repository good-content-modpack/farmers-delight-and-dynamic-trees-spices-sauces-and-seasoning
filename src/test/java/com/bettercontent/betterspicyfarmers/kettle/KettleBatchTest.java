package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import java.util.*;
import java.math.BigDecimal;

/** Dependency-free executable tests of actual production accounting. */
public final class KettleBatchTest {
    private static int assertions;
    private static void check(boolean pass,String message) { assertions++; if(!pass) throw new AssertionError(message); }
    public static void main(String[] args) {
        for(var profile:SpiceCatalog.sauces().values()) {
            Map<String,Integer> ingredients=new HashMap<>();
            profile.ingredientEquivalents().forEach((id,n) -> ingredients.put(id,n.intValue()));
            check(KettleBatch.matches(ingredients,profile.ingredientEquivalents()),profile.id()+" exact costs");
            for(String id:ingredients.keySet()) {
                Map<String,Integer> shortBatch=new HashMap<>(ingredients); shortBatch.merge(id,-1,Integer::sum);
                check(!KettleBatch.matches(shortBatch,profile.ingredientEquivalents()),profile.id()+" insufficient "+id);
            }
            Map<String,Integer> extra=new HashMap<>(ingredients); extra.put("not_a_spice",1);
            check(!KettleBatch.matches(extra,profile.ingredientEquivalents()),"unknown extras rejected");
            check(KettleBatch.canCommit(1000,null,0,profile.id()),"empty output accepts batch");
            for(int output=1;output<=1000;output++) check(!KettleBatch.canCommit(1000,profile.id(),output,profile.id()),"blocked output never partial consumes");
            for(int water=0;water<1000;water++) check(!KettleBatch.canCommit(water,null,0,profile.id()),"water insufficient");
        }
        int progress=0;
        for(int tick=0;tick<1199;tick++) progress=KettleBatch.advance(progress,true,true);
        check(progress==1199,"no early completion");
        check(KettleBatch.advance(progress,false,true)==1199,"cold pauses");
        check(KettleBatch.advance(progress,true,true)==1200,"1200 exact duration");
        check(KettleBatch.advance(1200,true,true)==1200,"blocked completion bounded");
        check(KettleBatch.advance(1199,true,false)==0,"invalid recipe resets");
        check(!KettleBatch.matches(Map.of("chilli",4),Map.of("chilli",Double.NaN)),"nonfinite recipe rejected");
        check(!KettleBatch.matches(Map.of("chilli",4),Map.of("chilli",.5)),"fractional item costs not rounded");
        check(KettleBatch.matches(Map.of("chilli",16),SpiceCatalog.sauce("hot_chilli_sauce").ingredientEquivalents()),"hot is16 not4");
        preparedForms();
        System.out.println("KettleBatchTest PASS "+assertions+" assertions across "+SpiceCatalog.sauces().size()+" sauces");
    }
    private static KettleBatch.SlotInput slot(double equivalent,int count) { return new KettleBatch.SlotInput("chilli",equivalent,count); }
    private static void preparedForms() {
        var single=SpiceCatalog.sauce("chilli_sauce").ingredientEquivalents();
        check(KettleBatch.plan(List.of(slot(.5,8)),single).counts().equals(List.of(8)),"eight chopped halves conserve four roots");
        check(KettleBatch.plan(List.of(slot(.5,7)),single)==null,"seven halves cannot make four roots");
        check(KettleBatch.plan(List.of(slot(1,3),slot(.5,2)),single).counts().equals(List.of(3,2)),"raw and prepared mix exact equivalents");
        check(KettleBatch.plan(List.of(slot(.25,16)),single).counts().equals(List.of(16)),"quarter pieces conserve equivalents");
        check(KettleBatch.plan(List.of(slot(.75,4),slot(.5,8)),Map.of("chilli",1d)).counts().equals(List.of(0,2)),"whole-item backtracking not greedy rounding");
        check(KettleBatch.plan(List.of(slot(.6,7)),single)==null,"surplus nonrepresentable fractional amount cannot round into a batch");
        check(KettleBatch.plan(List.of(slot(.1,1),slot(.2,1)),Map.of("chilli",.3))!=null,"decimal composition has no floating point tolerance exploit");
        check(KettleBatch.plan(List.of(slot(.1,1),slot(.2,1)),Map.of("chilli",.30000000000000004))==null,"almost-equal costs never silently round");
        var blend=List.of(new KettleBatch.SlotInput("ginger",.5,4),new KettleBatch.SlotInput("garlic",.5,4));
        check(KettleBatch.plan(blend,SpiceCatalog.sauce("ginger_garlic_sauce").ingredientEquivalents()).counts().equals(List.of(4,4)),"blend preserves both fixed root quantities");
        check(KettleBatch.plan(List.of(slot(.5,8),new KettleBatch.SlotInput("garlic",1,1)),single)==null,"unrelated root never weakens named composition");
        var before=KettleBatch.plan(List.of(slot(.5,8)),single);
        try {
            SpiceCatalog.configure(Map.of("chilli",100d));
            check(before.equals(KettleBatch.plan(List.of(slot(.5,8)),single)),"potency reload cannot alter consumption composition");
        } finally { SpiceCatalog.resetDefaults(); }
        for(var item:SpiceCatalog.preparations().entrySet()) {
            var ingredient=item.getValue();
            var profile=SpiceCatalog.sauces().values().stream().filter(p -> p.ingredientEquivalents().size()==1 && p.ingredientEquivalents().getOrDefault(ingredient.rootId(),0d)==4).findFirst().orElse(null);
            if(profile==null) continue;
            int pieces=BigDecimal.valueOf(4).divide(BigDecimal.valueOf(ingredient.rootEquivalents())).intValueExact();
            var typed=KettleBatch.plan(List.of(new KettleBatch.SlotInput(ingredient.rootId(),ingredient.rootEquivalents(),pieces)),profile.ingredientEquivalents());
            check(typed!=null && typed.counts().equals(List.of(pieces)),"typed canonical/prepared/legacy form conserves root composition: "+item.getKey());
        }
        boolean exceeded=false;
        try {
            KettleBatch.plan(List.of(slot(.101,64),slot(.103,64),slot(.107,64),slot(.109,64),slot(.113,64),slot(.127,64)),Map.of("chilli",16.0000001));
        } catch(KettleBatch.PlanningLimitException explicitLimit) { exceeded=true; }
        check(exceeded,"adversarial typed values produce explicit bounded rejection");
        // Independent exhaustive whole-item oracle across two heterogeneous slots.
        double[] equivalents={.1,.2,.25,.5,.6,.75,1,1.5,2};
        for(double a:equivalents) for(double b:equivalents) for(int ac=0;ac<=5;ac++) for(int bc=0;bc<=5;bc++) for(int target=1;target<=4;target++) {
            boolean possible=false;
            BigDecimal wanted=BigDecimal.valueOf(target);
            for(int ai=0;ai<=ac;ai++) for(int bi=0;bi<=bc;bi++)
                if(BigDecimal.valueOf(a).multiply(BigDecimal.valueOf(ai)).add(BigDecimal.valueOf(b).multiply(BigDecimal.valueOf(bi))).compareTo(wanted)==0) possible=true;
            var plan=KettleBatch.plan(List.of(slot(a,ac),slot(b,bc)),Map.of("chilli",(double)target));
            check((plan!=null)==possible,"exact planner matches exhaustive inventory oracle");
            if(plan!=null) {
                int ai=plan.counts().get(0),bi=plan.counts().get(1);
                check(ai>=0 && ai<=ac && bi>=0 && bi<=bc,"consumed counts within actual inventory");
                check(BigDecimal.valueOf(a).multiply(BigDecimal.valueOf(ai)).add(BigDecimal.valueOf(b).multiply(BigDecimal.valueOf(bi))).compareTo(wanted)==0,"exact conserved composition");
                check(plan.equals(KettleBatch.plan(List.of(slot(a,ac),slot(b,bc)),Map.of("chilli",(double)target))),"stable deterministic slot plan");
            }
        }
    }
}
