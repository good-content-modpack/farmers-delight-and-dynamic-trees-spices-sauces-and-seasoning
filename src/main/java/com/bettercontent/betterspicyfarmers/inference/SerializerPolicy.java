package com.bettercontent.betterspicyfarmers.inference;

import java.util.Set;

/** Exact pinned serializer/type admission, never a name guess from the output food.
 * MC47.4.22 RecipeSerializer registers crafting_shaped/shapeless and the five standard
 * cooking/stonecutting IDs. FD8765179 registers cooking/cutting; Create6.0.8 registers
 * each adapted processing serializer under the same local ID as its recipe type.
 */
public final class SerializerPolicy {
    private static final Set<String> STANDARD_IDENTICAL=Set.of("minecraft:smelting","minecraft:blasting",
            "minecraft:smoking","minecraft:campfire_cooking","minecraft:stonecutting","farmersdelight:cutting","farmersdelight:cooking");
    private static final Set<String> CREATE_TYPES=Set.of("create:milling","create:crushing","create:cutting","create:pressing","create:compacting","create:mixing","create:splashing","create:haunting");
    private SerializerPolicy() {}
    public static boolean standard(String type,String serializer) {
        if(type==null || serializer==null) return false;
        if(type.equals("minecraft:crafting")) return serializer.equals("minecraft:crafting_shaped") || serializer.equals("minecraft:crafting_shapeless");
        return type.equals(serializer) && STANDARD_IDENTICAL.contains(type);
    }
    public static boolean create(String type,String serializer) {
        return type!=null && serializer!=null && type.equals(serializer) && CREATE_TYPES.contains(type);
    }
}
