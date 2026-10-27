package com.bettercontent.betterspicyfarmers.cultivation;

import java.util.Map;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.*;
import static com.bettercontent.betterspicyfarmers.cultivation.CultivationEcologyFixtures.*;

/** Native item-use branch coverage at explicitly prepared ages; NOT natural growth/ripening proof. */
@GameTestHolder(MOD) @PrefixGameTestTemplate(false)
public final class PlantEcologyGameTests {
    @GameTest(template="empty",timeoutTicks=60)
    public static void chilliGreenPickVersusRipePropagation(GameTestHelper h) {
        var p=plot(h,PlantKind.CHILLI,5);var l=h.getLevel();var player=player(h,"green");
        var before=drops(l,p);use(h,player,p,false);delta(h,p,before,Map.of("green_chilli",2));
        check(h,l.getBlockState(p).getValue(SpicePlantBlock.AGE)==3,"Green fruit did not reset branching crop");
        var after=drops(l,p);use(h,player,p,false);delta(h,p,after,Map.of());
        l.setBlock(p,plant(PlantKind.CHILLI).defaultBlockState().setValue(SpicePlantBlock.AGE,7),3);
        before=drops(l,p);use(h,player,p,false);delta(h,p,before,Map.of("chilli",3));
        // Native recipe-manager proof that only ripe fruit, not green fruit, supplies this propagation recipe.
        var grid=new net.minecraft.world.inventory.TransientCraftingContainer(player.inventoryMenu,2,2);
        var recipe=(net.minecraft.world.item.crafting.CraftingRecipe)l.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(MOD,"cultivation/ripe_chilli_seeds")).orElseThrow();
        grid.setItem(0,new ItemStack(CultivationContent.item("green_chilli")));
        check(h,!recipe.matches(grid,l),"Green harvest incorrectly supplies ripe propagation recipe");
        grid.setItem(0,new ItemStack(CultivationContent.item("chilli")));
        check(h,recipe.matches(grid,l),"Ripe harvest cannot supply propagation recipe");
        var seeds=recipe.assemble(grid,l.registryAccess());check(h,seeds.is(CultivationContent.item("chilli_seeds")) && seeds.getCount()==3,"Ripe propagation native recipe yield changed");h.succeed();
    }
    private static void leavesThenMaturity(GameTestHelper h,PlantKind kind,Map<String,Integer> mature) {
        var p=plot(h,kind,3);var l=h.getLevel();var player=player(h,kind.id);var before=drops(l,p);
        use(h,player,p,false);delta(h,p,before,Map.of(kind.id+"_leaves",1));
        check(h,l.getBlockState(p).getValue(SpicePlantBlock.AGE)==3 && l.getBlockState(p).getValue(SpicePlantBlock.LEAF_TAKEN),kind+" interim harvest lost leaf-taken state/age");
        var after=drops(l,p);use(h,player,p,false);delta(h,p,after,Map.of());
        l.setBlock(p,l.getBlockState(p).setValue(SpicePlantBlock.AGE,7),3);
        before=drops(l,p);use(h,player,p,false);delta(h,p,before,mature);
        check(h,l.getBlockState(p).isAir(),kind+" mature root/pods should uproot instead of duplicable retained harvest");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=60) public static void wasabiInterimLeavesThenRootAndOffset(GameTestHelper h){leavesThenMaturity(h,PlantKind.WASABI,Map.of("wasabi",1,"wasabi_offset",1));}
    @GameTest(template="empty",timeoutTicks=60) public static void mustardYoungLeavesThenSeedPods(GameTestHelper h){leavesThenMaturity(h,PlantKind.MUSTARD,Map.of("mustard_seeds",4));}
    @GameTest(template="empty",timeoutTicks=60)
    public static void onionBulbChoiceVersusBoltedUmbel(GameTestHelper h) {
        var p=plot(h,PlantKind.ONION,5);var l=h.getLevel();var player=player(h,"onion");var before=drops(l,p);
        use(h,player,p,true);delta(h,p,before,Map.of("onion",1));check(h,l.getBlockState(p).isAir(),"Onion bulb harvest did not uproot");
        p=plot(h,PlantKind.ONION,7);before=drops(l,p);use(h,player,p,false);delta(h,p,before,Map.of("onion_seeds",3));
        check(h,l.getBlockState(p).isAir(),"Bolted onion umbel did not uproot");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=60)
    public static void gingerPartialClumpVersusFullUproot(GameTestHelper h) {
        var p=plot(h,PlantKind.GINGER,7);var l=h.getLevel();var player=player(h,"ginger");var before=drops(l,p);
        use(h,player,p,false);delta(h,p,before,Map.of("ginger",1));
        check(h,l.getBlockState(p).is(plant(PlantKind.GINGER)) && l.getBlockState(p).getValue(SpicePlantBlock.AGE)==3,"Partial rhizome harvest failed to retain clump");
        var after=drops(l,p);use(h,player,p,false);delta(h,p,after,Map.of());
        l.setBlock(p,l.getBlockState(p).setValue(SpicePlantBlock.AGE,7),3);before=drops(l,p);
        use(h,player,p,true);delta(h,p,before,Map.of("ginger",3));check(h,l.getBlockState(p).isAir(),"Full rhizome harvest retained duplicable plant");h.succeed();
    }
}
