package com.bettercontent.betterspicyfarmers.sauce.create;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Resource accounting tests complement (not replace) actual native basin fixtures. */
public final class SauceMixingDataTest {
    private static int assertions;
    private static void check(boolean pass,String detail) { assertions++; if(!pass) throw new AssertionError(detail); }
    @Test public void mixingResourcesConserveCanonicalComposition() throws Exception { main(new String[0]); }
    public static void main(String[] args) throws Exception {
        for(var profile:SpiceCatalog.sauces().values()) {
            String path="data/better_spicy_farmers/recipes/sauce/create/"+profile.id()+".json";
            InputStream input=SauceMixingDataTest.class.getClassLoader().getResourceAsStream(path);
            check(input!=null,"recipe resource exists: "+profile.id());
            JsonObject recipe;
            try(var reader=new InputStreamReader(input,StandardCharsets.UTF_8)) { recipe=JsonParser.parseReader(reader).getAsJsonObject(); }
            check(recipe.get("type").getAsString().equals("create:mixing"),"native MIXING serializer");
            check(recipe.get("heatRequirement").getAsString().equals("heated"),"Create heated requirement");
            check(recipe.get("processingTime").getAsInt()==1200,"declared1200 duration, native speed scaling separate");
            JsonArray conditions=recipe.getAsJsonArray("conditions");
            check(conditions.size()==1 && conditions.get(0).getAsJsonObject().get("type").getAsString().equals("forge:mod_loaded") && conditions.get(0).getAsJsonObject().get("modid").getAsString().equals("create"),"Forge skips recipe before serializer lookup when Create absent");
            Map<String,Double> equivalents=new TreeMap<>();
            int water=0,itemEntries=0;
            for(JsonElement element:recipe.getAsJsonArray("ingredients")) {
                JsonObject ingredient=element.getAsJsonObject();
                if(ingredient.has("item")) {
                    var known=SpiceCatalog.ingredient(ingredient.get("item").getAsString()).orElseThrow();
                    equivalents.merge(known.rootId(),known.rootEquivalents(),Double::sum); itemEntries++;
                } else {
                    check(ingredient.get("fluid").getAsString().equals("minecraft:water"),"only water input");
                    water+=ingredient.get("amount").getAsInt();
                }
            }
            check(water==1000,"1000mB input conserved");
            check(equivalents.equals(profile.ingredientEquivalents()),"fixed exact root-equivalent composition for "+profile.id());
            check(itemEntries<=64,"within actual inherited Create6.0.8 BasinRecipe input limit");
            if(profile.id().equals("hot_chilli_sauce")) check(itemEntries==16,"hot recipe contains all16 roots, never truncates to9 or4");
            JsonArray results=recipe.getAsJsonArray("results");
            check(results.size()==1,"no unaccounted item/byproduct outputs");
            JsonObject result=results.get(0).getAsJsonObject();
            check(result.get("fluid").getAsString().equals("better_spicy_farmers:"+profile.id()),"one canonical named fluid identity");
            check(result.get("amount").getAsInt()==1000,"1000mB batch yield");
            double inputUnits=equivalents.entrySet().stream().mapToDouble(e -> SpiceCatalog.units(e.getKey())*e.getValue()).sum();
            check(Math.abs(inputUnits-profile.unitsPerMb()*1000)<1e-10,"yield potency conserves root input units");
        }
        System.out.println("SauceMixingDataTest PASS "+assertions+" assertions across "+SpiceCatalog.sauces().size()+" mixing recipes; native execution separate");
    }
}
