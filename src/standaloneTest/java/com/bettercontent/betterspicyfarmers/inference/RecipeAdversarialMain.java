package com.bettercontent.betterspicyfarmers.inference;

import java.util.*;

/** Actual production-policy/graph adversaries, including serializer impersonation and deep inputs. */
public final class RecipeAdversarialMain {
    private static int assertions;
    private static void check(boolean value,String description) { assertions++; if(!value) throw new AssertionError(description); }
    public static void serializers() {
        List<String> failures=new ArrayList<>();
        String[][] rejected={{"minecraft:crafting","foreign:dynamic_food"},{"minecraft:smelting","foreign:conditional_output"},
                {"farmersdelight:cutting","foreign:random_cut"},{"minecraft:crafting",null},{"minecraft:crafting","minecraft:smelting"}};
        for(String[] input:rejected) { assertions++; if(SerializerPolicy.standard(input[0],input[1])) failures.add("unknown/mismatched serializer admitted: "+Arrays.toString(input)); }
        assertions++; if(SerializerPolicy.create("create:milling","foreign:probabilistic_mill")) failures.add("foreign Create serializer admitted");
        assertions++; if(SerializerPolicy.create("create:mixing",null)) failures.add("missing Create serializer admitted");
        if(!failures.isEmpty()) throw new AssertionError(String.join("; ",failures));
        check(SerializerPolicy.standard("minecraft:crafting","minecraft:crafting_shaped"),"actual pinned shaped identity");
        check(SerializerPolicy.standard("minecraft:crafting","minecraft:crafting_shapeless"),"actual pinned shapeless identity");
        for(String id:List.of("smelting","blasting","smoking","campfire_cooking","stonecutting"))
            check(SerializerPolicy.standard("minecraft:"+id,"minecraft:"+id),"actual vanilla identity "+id);
        for(String id:List.of("cutting","cooking")) check(SerializerPolicy.standard("farmersdelight:"+id,"farmersdelight:"+id),"actual FD identity "+id);
        for(String id:List.of("milling","crushing","cutting","pressing","compacting","mixing","splashing","haunting"))
            check(SerializerPolicy.create("create:"+id,"create:"+id),"actual Create identity "+id);
        check(!SerializerPolicy.standard("foreign:food","minecraft:crafting_shaped"),"known serializer cannot bless a foreign recipe type");
        check(!SerializerPolicy.create("create:sequenced_assembly","create:sequenced_assembly"),"unadapted processing remains closed");
    }
    public static void deepGraph() {
        List<RecipeGraph.Route> recipes=new ArrayList<>();
        String previous="canonical:root";
        for(int i=15999;i>=0;i--) {
            String id=String.format(Locale.ROOT,"chain:%05d",i);
            recipes.add(new RecipeGraph.Route(id,1,List.of(new RecipeGraph.Ingredient(List.of(previous),1)))); previous=id;
        }
        Map<String,Double> resolved=RecipeGraph.resolve(Map.of("canonical:root",1D),recipes);
        check(resolved.size()==16001,"every deep DAG vertex resolved");
        for(double value:resolved.values()) check(value==1D,"deep DAG conserves exact root amount");
        recipes.add(new RecipeGraph.Route("cycle:a",1,List.of(new RecipeGraph.Ingredient(List.of("cycle:b"),1))));
        recipes.add(new RecipeGraph.Route("cycle:b",1,List.of(new RecipeGraph.Ingredient(List.of("cycle:a"),1))));
        recipes.add(new RecipeGraph.Route("cycle:downstream",2,List.of(new RecipeGraph.Ingredient(List.of("cycle:a"),1),new RecipeGraph.Ingredient(List.of("canonical:root"),1))));
        resolved=RecipeGraph.resolve(Map.of("canonical:root",1D),recipes);
        check(resolved.get("cycle:a")==0 && resolved.get("cycle:b")==0,"unanchored cycle contributes zero");
        check(resolved.get("cycle:downstream")==.5,"zero cycle cannot erase separately guaranteed rooted ingredient");
        recipes.add(new RecipeGraph.Route("chain:15999",1,List.of(new RecipeGraph.Ingredient(List.of("chain:00000"),1))));
        resolved=RecipeGraph.resolve(Map.of("canonical:root",1D),recipes);
        for(var entry:resolved.entrySet()) if(entry.getKey().startsWith("chain:")) check(entry.getValue()==0D,"deep16000-vertex cyclic component stays exactly zero");
        check(resolved.get("canonical:root")==1D,"even deep cycles cannot alter canonical terminal anchors");
    }
    private static double oracle(String id,Map<String,Double> roots,Map<String,List<RecipeGraph.Route>> routes,Set<String> cyclic,Map<String,Double> memo) {
        if(roots.containsKey(id)) return roots.get(id);
        if(cyclic.contains(id)) return 0;
        if(memo.containsKey(id)) return memo.get(id);
        double minimum=Double.POSITIVE_INFINITY;
        for(var route:routes.getOrDefault(id,List.of())) {
            double sum=0;
            for(var input:route.ingredients()) {
                double amount=Double.POSITIVE_INFINITY;
                for(String alternative:input.alternatives()) amount=Math.min(amount,oracle(alternative,roots,routes,cyclic,memo));
                sum+=(Double.isFinite(amount) ? amount : 0)*input.count();
            }
            minimum=Math.min(minimum,sum/route.yield());
        }
        double result=Double.isFinite(minimum) ? minimum : 0; memo.put(id,result); return result;
    }
    public static void smallGraphOracle() {
        for(int seed=0;seed<256;seed++) {
            Random random=new Random(seed); Map<String,Double> roots=Map.of("root:hot",1D,"root:weak",.1D);
            List<String> ids=new ArrayList<>(List.of("root:hot","root:weak","plain:unknown"));
            for(int i=0;i<12;i++) ids.add("food:"+i);
            List<RecipeGraph.Route> recipes=new ArrayList<>(); Map<String,List<RecipeGraph.Route>> byOutput=new HashMap<>();
            Map<String,Set<String>> dependencies=new HashMap<>(); for(String id:ids) dependencies.put(id,new HashSet<>());
            for(String id:ids) for(int r=random.nextInt(4);r>0;r--) {
                List<RecipeGraph.Ingredient> inputs=new ArrayList<>();
                for(int k=random.nextInt(4);k>0;k--) {
                    List<String> alternatives=new ArrayList<>();
                    for(int a=1+random.nextInt(3);a>0;a--) alternatives.add(ids.get(random.nextInt(ids.size())));
                    inputs.add(new RecipeGraph.Ingredient(alternatives,1+random.nextInt(3)));
                    if(!roots.containsKey(id)) dependencies.get(id).addAll(alternatives);
                }
                var route=new RecipeGraph.Route(id,1+random.nextInt(4),inputs); recipes.add(route); byOutput.computeIfAbsent(id,x -> new ArrayList<>()).add(route);
            }
            // Independent small-input oracle: per-node transitive reachability, not SCC traversal.
            Set<String> cyclic=new HashSet<>();
            for(String start:ids) {
                Set<String> seen=new HashSet<>(); Deque<String> queue=new ArrayDeque<>(dependencies.get(start));
                while(!queue.isEmpty()) {
                    String current=queue.removeFirst(); if(current.equals(start)) { cyclic.add(start); break; }
                    if(seen.add(current)) queue.addAll(dependencies.get(current));
                }
            }
            var actual=RecipeGraph.resolve(roots,recipes); Map<String,Double> memo=new HashMap<>();
            for(String id:actual.keySet()) check(actual.get(id).equals(oracle(id,roots,byOutput,cyclic,memo)),"independent alternative/recipe/cycle oracle seed="+seed+" id="+id);
            Collections.shuffle(recipes,random); check(actual.equals(RecipeGraph.resolve(roots,recipes)),"random graph recipe-order invariance");
        }
    }
    public static void runAll() { assertions=0; serializers(); deepGraph(); smallGraphOracle(); System.out.println("Adversarial recipe production suite PASS assertions="+assertions); }
    public static void main(String[] args) {
        assertions=0;
        if(args.length==0) runAll(); else if(args[0].equals("serializers")) serializers(); else if(args[0].equals("deep")) deepGraph(); else throw new IllegalArgumentException("Unknown case");
    }
}
