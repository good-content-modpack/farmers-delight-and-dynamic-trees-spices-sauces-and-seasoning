package com.bettercontent.betterspicyfarmers.seasoning;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Configuration/class-metadata boundary test, not a Forge/Mixin bootstrap acceptance test. */
public final class MixinNamespaceMain {
    private static int assertions;
    private static void check(boolean value,String message) { assertions++; if(!value) throw new AssertionError(message); }
    private static JsonObject configuration(String resource) throws IOException {
        try(InputStream input=MixinNamespaceMain.class.getClassLoader().getResourceAsStream(resource)) {
            if(input==null) throw new AssertionError("Missing real mixin configuration: "+resource);
            return new JsonParser().parse(new InputStreamReader(input,StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    public static void runAll() throws Exception {
        assertions=0;
        List<JsonObject> configs=List.of(configuration("better_spicy_farmers.diet.mixins.json"),configuration("better_spicy_farmers.seasoning.mixins.json"));
        List<String> support=List.of(
                "com.bettercontent.betterspicyfarmers.integration.diet.DietIntegration",
                "com.bettercontent.betterspicyfarmers.integration.diet.SpiceResult",
                "com.bettercontent.betterspicyfarmers.integration.diet.DietMixinPlugin",
                "com.bettercontent.betterspicyfarmers.seasoning.SeasoningMixinPlugin",
                "com.bettercontent.betterspicyfarmers.seasoning.PlacedFoodAdapters",
                "com.bettercontent.betterspicyfarmers.seasoning.ServingContext",
                "com.bettercontent.betterspicyfarmers.seasoning.SeasoningContent");
        Set<String> registered=new TreeSet<>();
        for(JsonObject config:configs) {
            String prefix=config.get("package").getAsString()+".";
            check(config.get("required").getAsBoolean(),"required native mixins remain mandatory");
            check(config.getAsJsonObject("injectors").get("defaultRequire").getAsInt()==1,"injection failure must not be suppressed");
            check(config.get("refmap").getAsString().equals("better_spicy_farmers.refmap.json"),"shared generated refmap identity retained");
            String plugin=config.get("plugin").getAsString();
            check(!plugin.startsWith(prefix),"plugin outside its excluded mixin namespace");
            check(Class.forName(plugin,false,MixinNamespaceMain.class.getClassLoader()).getName().equals(plugin),"configured plugin class exists without initialization");
            for(JsonElement entry:config.getAsJsonArray("mixins")) {
                String name=prefix+entry.getAsString();
                check(registered.add(name),"mixin registered once");
                check(Class.forName(name,false,MixinNamespaceMain.class.getClassLoader()).getName().equals(name),"configured relocated mixin class exists");
            }
            for(String name:support) {
                check(!name.startsWith(prefix),"ordinary runtime/support class outside excluded namespace: "+name);
                check(Class.forName(name,false,MixinNamespaceMain.class.getClassLoader()).getName().equals(name),"ordinary support class resolves without initialization");
            }
        }
        check(configs.get(0).get("package").getAsString().equals("com.bettercontent.betterspicyfarmers.integration.diet.mixin"),"Diet exclusion narrowed to actual mixin-only subpackage");
        check(registered.contains("com.bettercontent.betterspicyfarmers.integration.diet.mixin.DietApiMixin"),"Diet API mixin retained");
        check(registered.contains("com.bettercontent.betterspicyfarmers.integration.diet.mixin.DietTrackerMixin"),"Diet tracker mixin retained");
        check(registered.contains("com.bettercontent.betterspicyfarmers.integration.diet.mixin.DietFinishMixin"),"Diet paid-finish mixin retained");
        System.out.println("Mixin configuration/class namespace suite PASS assertions="+assertions);
    }
    public static void main(String[] args) throws Exception { runAll(); }
}
