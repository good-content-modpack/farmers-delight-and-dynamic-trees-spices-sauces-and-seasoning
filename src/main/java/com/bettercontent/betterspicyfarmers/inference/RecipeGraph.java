package com.bettercontent.betterspicyfarmers.inference;

import java.util.*;

/** Registry-independent conservative whole-item recipe analysis, rebuilt only at reload.
 * Iterative SCC discovery/evaluation keeps adversarially deep datapacks off the JVM stack.
 */
public final class RecipeGraph {
    public record Ingredient(List<String> alternatives, int count) {
        public Ingredient {
            alternatives = alternatives.stream().distinct().sorted().toList();
            if (count <= 0) throw new IllegalArgumentException("Ingredient count");
        }
    }
    public record Route(String output, int yield, List<Ingredient> ingredients) {
        public Route {
            if (yield <= 0) throw new IllegalArgumentException("Recipe yield");
            Objects.requireNonNull(output); ingredients = List.copyOf(ingredients);
        }
    }
    private record Frame(String id,Iterator<String> edges) {}
    private RecipeGraph() {}
    public static Map<String,Double> resolve(Map<String,Double> roots, Collection<Route> recipes) {
        roots.forEach((id,n) -> { if (id == null || n == null || !Double.isFinite(n) || n < 0) throw new IllegalArgumentException("Root potency"); });
        Map<String,List<Route>> routes = new TreeMap<>();
        for (Route route : recipes) routes.computeIfAbsent(route.output(), ignored -> new ArrayList<>()).add(route);
        Set<String> ids = new TreeSet<>(roots.keySet()); ids.addAll(routes.keySet());
        for (Route route : recipes) for (Ingredient ingredient : route.ingredients()) ids.addAll(ingredient.alternatives());
        Map<String,Set<String>> edges=new TreeMap<>(), reverse=new TreeMap<>();
        for(String id:ids) { edges.put(id,new TreeSet<>()); reverse.put(id,new TreeSet<>()); }
        for(String id:ids) if(!roots.containsKey(id)) for(Route route:routes.getOrDefault(id,List.of()))
            for(Ingredient ingredient:route.ingredients()) edges.get(id).addAll(ingredient.alternatives());
        for(String id:ids) for(String dependency:edges.get(id)) reverse.get(dependency).add(id);
        // Canonical roots terminate graph edges, even if reversible recipes exist. All
        // other cyclic components remain exactly zero; no potency is minted by a loop.
        Set<String> cyclic=cyclic(ids,edges,reverse);
        Map<String,Integer> pending=new HashMap<>(); NavigableSet<String> ready=new TreeSet<>();
        for(String id:ids) {
            int count=cyclic.contains(id) ? 0 : edges.get(id).size(); pending.put(id,count);
            if(count==0) ready.add(id);
        }
        Map<String,Double> result=new TreeMap<>();
        while(!ready.isEmpty()) {
            String id=ready.pollFirst();
            result.put(id,value(id,roots,routes,cyclic,result));
            for(String dependent:reverse.get(id)) {
                int count=pending.get(dependent);
                if(count>0) { pending.put(dependent,count-1); if(count==1) ready.add(dependent); }
            }
        }
        // SCC removal must leave a DAG. Retain a finite nonnegative fail-closed answer
        // even if an unexpected structural input violates that invariant.
        for(String id:ids) result.putIfAbsent(id,0D);
        return Collections.unmodifiableMap(result);
    }
    private static double value(String id, Map<String,Double> roots, Map<String,List<Route>> routes,
                                Set<String> cyclic, Map<String,Double> resolved) {
        if (roots.containsKey(id)) return roots.get(id);
        if (cyclic.contains(id)) return 0;
        List<Route> candidates = routes.get(id);
        if (candidates == null || candidates.isEmpty()) return 0;
        double minimum = Double.POSITIVE_INFINITY;
        for (Route route : candidates) {
            double sum = 0;
            for (Ingredient ingredient : route.ingredients()) {
                double guaranteed = Double.POSITIVE_INFINITY;
                for (String alternative : ingredient.alternatives())
                    guaranteed = Math.min(guaranteed,resolved.getOrDefault(alternative,0D));
                if (!Double.isFinite(guaranteed)) guaranteed = 0;
                sum += guaranteed * ingredient.count();
            }
            double amount = sum / route.yield();
            minimum = Math.min(minimum, Double.isFinite(amount) ? amount : 0);
        }
        return Double.isFinite(minimum) && minimum >= 0 ? minimum : 0;
    }
    private static Set<String> cyclic(Set<String> ids,Map<String,Set<String>> edges,Map<String,Set<String>> reverse) {
        Set<String> visited=new HashSet<>(); List<String> finished=new ArrayList<>(); Deque<Frame> walk=new ArrayDeque<>();
        for(String start:ids) {
            if(!visited.add(start)) continue;
            walk.push(new Frame(start,edges.get(start).iterator()));
            while(!walk.isEmpty()) {
                Frame frame=walk.peek();
                if(frame.edges().hasNext()) {
                    String next=frame.edges().next();
                    if(visited.add(next)) walk.push(new Frame(next,edges.get(next).iterator()));
                } else { finished.add(frame.id()); walk.pop(); }
            }
        }
        Set<String> assigned=new HashSet<>(),cyclic=new HashSet<>(); Deque<String> component=new ArrayDeque<>();
        for(int i=finished.size()-1;i>=0;i--) {
            String start=finished.get(i); if(!assigned.add(start)) continue;
            List<String> members=new ArrayList<>(); component.push(start);
            while(!component.isEmpty()) {
                String id=component.pop(); members.add(id);
                for(String next:reverse.get(id)) if(assigned.add(next)) component.push(next);
            }
            if(members.size()>1 || edges.get(start).contains(start)) cyclic.addAll(members);
        }
        return cyclic;
    }
}
