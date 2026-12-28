package com.goodcontent.spicesandseasoning.inference;

import com.goodcontent.spicesandseasoning.api.SpiceCatalog;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.registries.ForgeRegistries;
import vectorwing.farmersdelight.common.crafting.CuttingBoardRecipe;
import java.util.*;

public final class RecipeInference {
    public record ResultFailure(String recipeId,String exceptionClass) {
        public ResultFailure {
            if(recipeId==null || recipeId.isBlank() || exceptionClass==null || exceptionClass.isBlank())
                throw new IllegalArgumentException("Failure identity required");
        }
    }
    /** Full immutable diagnostics remain available even when operator output is bounded. */
    public record Status(boolean derivedDisabled,int recipeCount,int supportedRecipeCount,int routeCount,
                         int positiveCulinaryCount,int positiveDerivedCulinaryCount,
                         List<ResultFailure> resultFailures,List<String> diagnostics) {
        public static final int DISPLAY_LIMIT=32;
        public Status {
            if(recipeCount<0 || supportedRecipeCount<0 || routeCount<0 || positiveCulinaryCount<0 || positiveDerivedCulinaryCount<0)
                throw new IllegalArgumentException("Negative diagnostic count");
            resultFailures=resultFailures.stream().sorted(Comparator.comparing(ResultFailure::recipeId).thenComparing(ResultFailure::exceptionClass)).toList();
            diagnostics=diagnostics.stream().sorted().toList();
        }
        public List<ResultFailure> displayedFailures() { return resultFailures.subList(0,Math.min(DISPLAY_LIMIT,resultFailures.size())); }
        public String operatorSummary() {
            String failures=displayedFailures().stream().map(f -> f.recipeId()+" ["+f.exceptionClass()+"]").collect(java.util.stream.Collectors.joining(", "));
            int omitted=resultFailures.size()-displayedFailures().size();
            return "Derived Spice "+(derivedDisabled ? "DISABLED (conservative fail-closed); canonical roots/preparations and explicit sauce doses remain available" : "available")+
                    "; recipes="+recipeCount+", supported="+supportedRecipeCount+", routes="+routeCount+
                    ", positiveCulinary="+positiveCulinaryCount+", positiveDerivedCulinary="+positiveDerivedCulinaryCount+
                    ", resultFailures="+resultFailures.size()+": "+failures+(omitted>0 ? "; "+omitted+" further failure identities retained in status()" : "");
        }
    }
    /** Recipe object identities distinguish actual reloads; duplicate startup/sync callbacks
     * for the same immutable recipe batch and anchor values do not repeat the ERROR.
     */
    public record ReloadIdentity(Object manager,List<Object> recipeIdentities,Map<String,Double> anchors) {
        public ReloadIdentity { recipeIdentities=List.copyOf(recipeIdentities); anchors=Collections.unmodifiableMap(new TreeMap<>(anchors)); }
        public boolean sameReload(ReloadIdentity other) {
            if(other==null || manager!=other.manager || !anchors.equals(other.anchors) || recipeIdentities.size()!=other.recipeIdentities.size()) return false;
            for(int i=0;i<recipeIdentities.size();i++) if(recipeIdentities.get(i)!=other.recipeIdentities.get(i)) return false;
            return true;
        }
    }
    /** One volatile publication carries both values and their qualification status. */
    public record Snapshot(Map<String,Double> units,Status status,ReloadIdentity reload,boolean failureReported) {
        public Snapshot { units=Collections.unmodifiableMap(new TreeMap<>(units)); Objects.requireNonNull(status); Objects.requireNonNull(reload); }
        public boolean shouldReportFailureAfter(Snapshot previous) {
            return status.derivedDisabled() && !(reload.sameReload(previous.reload()) && previous.failureReported());
        }
        public static Snapshot capture(Map<String,Double> units,Status status,ReloadIdentity reload,Snapshot previous) {
            boolean reported=reload.sameReload(previous.reload()) && previous.failureReported();
            return new Snapshot(units,status,reload,reported || status.derivedDisabled());
        }
        public static Snapshot empty() {
            return new Snapshot(Map.of(),new Status(false,0,0,0,0,0,List.of(),List.of()),new ReloadIdentity(null,List.of(),Map.of()),false);
        }
    }
    private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
    private static volatile Snapshot serverSnapshot=Snapshot.empty(), clientSnapshot=Snapshot.empty();
    private static final Set<String> PREPARED=Set.of("chopped_chilli","ground_black_pepper","grated_wasabi","grated_horseradish",
            "crushed_mustard","wet_mustard","chopped_ginger","chopped_garlic","chopped_onion","ground_sichuan_pepper","ground_cinnamon","ground_cloves","garlic_clove","uncured_garlic","pepper_berries","pepper_spikes","sichuan_pepper_fruit");
    private static final Set<String> NON_CULINARY=Set.of("chilli_seeds","wasabi_offset","horseradish_crown","onion_seeds","sichuan_pepper_seeds","wasabi_leaves","mustard_leaves");
    private RecipeInference() {}
    public static double units(ItemStack stack) { return units(null,stack); }
    public static double units(net.minecraft.world.entity.player.Player player,ItemStack stack) {
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        Snapshot server=serverSnapshot,client=clientSnapshot;
        var snapshot=player!=null ? (player.level().isClientSide ? client.units() : server.units()) : (!server.units().isEmpty() ? server.units() : client.units());
        return id == null ? 0 : snapshot.getOrDefault(id.toString(),0D);
    }
    public static Map<String,Double> snapshot() { return serverSnapshot.units(); }
    public static Snapshot snapshotState(boolean clientSide) { return clientSide ? clientSnapshot : serverSnapshot; }
    public static Status status() { return serverSnapshot.status(); }
    public static Status status(boolean clientSide) { return snapshotState(clientSide).status(); }
    public static List<String> diagnostics() { return serverSnapshot.status().diagnostics(); }
    public static void clearServer() { serverSnapshot=Snapshot.empty(); }
    public static void clearClient() { clientSnapshot=Snapshot.empty(); }
    public static void rebuild(MinecraftServer server) { rebuild(server.getRecipeManager(),server.registryAccess(),false); }
    private static boolean culinary(ItemStack stack) {
        var id=ForgeRegistries.ITEMS.getKey(stack.getItem());
        if(id==null) return false;
        if(SpiceCatalog.ingredient(id.toString()).isPresent() || Set.of("ubesdelight:garlic_crate","ubesdelight:ginger_crate","farmersdelight:onion_crate").contains(id.toString())) return true;
        if(id.getNamespace().equals("spices_and_seasoning")) {
            if(NON_CULINARY.contains(id.getPath())) return false;
            if(PREPARED.contains(id.getPath()) || SpiceCatalog.roots().containsKey(id.getPath())) return true;
        }
        return stack.isEdible() || com.goodcontent.spicesandseasoning.seasoning.PlacedFoodAdapters.isSupportedItem(stack);
    }
    public static void rebuildClient(RecipeManager manager,net.minecraft.core.RegistryAccess registry) { rebuild(manager,registry,true); }
    static Map<String,Double> preparationAnchors(Map<String, SpiceCatalog.IngredientEquivalent> preparations) {
        Map<String,Double> roots = new TreeMap<>();
        preparations.forEach((id,equivalent) -> roots.put(id,equivalent.units()));
        NON_CULINARY.forEach(id -> roots.putIfAbsent("spices_and_seasoning:"+id,0D));
        return roots;
    }
    private static synchronized void rebuild(RecipeManager manager,net.minecraft.core.RegistryAccess registry,boolean client) {
        var roots = preparationAnchors(SpiceCatalog.preparations());
        List<RecipeGraph.Route> routes = new ArrayList<>(); List<String> skipped = new ArrayList<>();
        List<ResultFailure> resultFailures=new ArrayList<>(); Set<String> culinaryIds=new HashSet<>();
        for(String id:roots.keySet()) if(ForgeRegistries.ITEMS.containsKey(new net.minecraft.resources.ResourceLocation(id))) culinaryIds.add(id);
        List<Recipe<?>> recipes=manager.getRecipes().stream().sorted(Comparator.comparing(r -> r.getId().toString())).toList();
        int supportedRecipes=0;
        for (Recipe<?> recipe : recipes) {
            List<ItemStack> outputs;
            boolean create=net.minecraftforge.fml.ModList.get().isLoaded("create") && CreateRecipeAdapter.processing(recipe);
            try {
                // FD exposes every chance-result at maximum count; Fortune changes probability only.
                outputs=recipe instanceof CuttingBoardRecipe cut ? cut.getResults() : create ? CreateRecipeAdapter.outputs(recipe) : List.of(recipe.getResultItem(registry));
            } catch(RuntimeException invalid) {
                resultFailures.add(new ResultFailure(recipe.getId().toString(),invalid.getClass().getName()));
                skipped.add(recipe.getId()+": result lookup failed "+invalid.getClass().getName()); continue;
            }
            try {
                for(ItemStack output:outputs) if(!output.isEmpty() && culinary(output)) {
                    var outputId=ForgeRegistries.ITEMS.getKey(output.getItem()); if(outputId!=null) culinaryIds.add(outputId.toString());
                }
                var type = ForgeRegistries.RECIPE_TYPES.getKey(recipe.getType());
                var serializer=ForgeRegistries.RECIPE_SERIALIZERS.getKey(recipe.getSerializer());
                boolean supported=SerializerPolicy.standard(type==null ? null : type.toString(),serializer==null ? null : serializer.toString());
                if(create ? !CreateRecipeAdapter.supported(recipe) : !supported || (recipe.isSpecial() && !(recipe instanceof CuttingBoardRecipe) && !(recipe instanceof vectorwing.farmersdelight.common.crafting.CookingPotRecipe))) {
                    skipped.add(recipe.getId()+": unsupported serializer/type route "+serializer+" / "+type); zero(outputs,routes); continue;
                }
                List<RecipeGraph.Ingredient> ingredients = new ArrayList<>();
                for (Ingredient ingredient : recipe.getIngredients()) {
                    if (ingredient.isEmpty()) continue;
                    List<String> alternatives = new ArrayList<>();
                    for (ItemStack stack : ingredient.getItems()) {
                        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
                        if (id != null) alternatives.add(id.toString());
                    }
                    ingredients.add(new RecipeGraph.Ingredient(alternatives,1));
                }
                List<OutputBudget.Output> budget=new ArrayList<>();
                for(ItemStack output:outputs) if(!output.isEmpty()) {
                    var id=ForgeRegistries.ITEMS.getKey(output.getItem());
                    if(id!=null) budget.add(new OutputBudget.Output(id.toString(),output.getCount(),culinary(output)));
                }
                routes.addAll(OutputBudget.routes(budget,ingredients)); supportedRecipes++;
            } catch(RuntimeException invalid) {
                skipped.add(recipe.getId()+": ingredient/output adapter failed "+invalid.getClass().getSimpleName()); zero(outputs,routes);
            }
        }
        boolean disabled=!resultFailures.isEmpty();
        // Unidentified foreign outputs retain exactly the existing conservative fallback.
        Map<String,Double> resolved=disabled ? Collections.unmodifiableMap(roots) : RecipeGraph.resolve(roots,routes);
        int positive=0,derivedPositive=0;
        for(var entry:resolved.entrySet()) if(entry.getValue()>0 && culinaryIds.contains(entry.getKey())) {
            positive++; if(!roots.containsKey(entry.getKey())) derivedPositive++;
        }
        Status status=new Status(disabled,recipes.size(),supportedRecipes,routes.size(),positive,derivedPositive,resultFailures,skipped);
        ReloadIdentity identity=new ReloadIdentity(manager,recipes.stream().map(r -> (Object)r).toList(),roots);
        Snapshot previous=client ? clientSnapshot : serverSnapshot;
        Snapshot next=Snapshot.capture(resolved,status,identity,previous);
        boolean report=!client && next.shouldReportFailureAfter(previous);
        if(client) clientSnapshot=next; else serverSnapshot=next;
        // Exactly one bounded server-side summary per failed recipe/profile batch. Client
        // failures remain fully visible through status(true), without duplicate log spam.
        if(report) LOGGER.error(status.operatorSummary());
    }
    private static void zero(List<ItemStack> outputs,List<RecipeGraph.Route> routes) {
        for(ItemStack output:outputs) if(!output.isEmpty()) {
            var id=ForgeRegistries.ITEMS.getKey(output.getItem());
            if(id!=null) routes.add(new RecipeGraph.Route(id.toString(),Math.max(1,output.getCount()),List.of()));
        }
    }
}
