package com.bettercontent.betterspicyfarmers.sauce.create;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.cultivation.CultivationContent;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.*;

/** Nonshipping native algorithm fixture. Actual placed basins, real recipe manager,
 * native mixer lookup and the BasinRecipe transaction invoked by the mixer.
 * This is NOT a powered kinetic-block/pipe integration or duration measurement.
 */
@GameTestHolder(SauceContent.MOD)
@PrefixGameTestTemplate(false)
public final class SauceMixingGameTests {
    /** Exposes only the native protected query; no overrides, injected recipe,
     * private-field writes, speed forcing, or replacement transaction logic. */
    private static final class MixerLookup extends MechanicalMixerBlockEntity {
        MixerLookup(Level level,BlockPos basin) {
            super(AllBlockEntityTypes.MECHANICAL_MIXER.get(),basin.above(2),AllBlocks.MECHANICAL_MIXER.getDefaultState());
            setLevel(level);
        }
        List<Recipe<?>> candidates() { return getMatchingRecipes(); }
    }
    private static ResourceLocation recipeId(String id) { return new ResourceLocation(SauceContent.MOD,"sauce/create/"+id); }
    private static MixingRecipe recipe(GameTestHelper helper,String id) {
        Recipe<?> found=helper.getLevel().getRecipeManager().byKey(recipeId(id)).orElseThrow(() -> new AssertionError("Missing loaded mixing recipe "+id));
        helper.assertTrue(found instanceof MixingRecipe,"real Create mixing serializer: "+id);
        helper.assertTrue(found.getType()==AllRecipeTypes.MIXING.getType(),"native MIXING recipe type: "+id);
        return (MixingRecipe)found;
    }
    private static BasinBlockEntity basin(GameTestHelper helper,int index,boolean heated) {
        BlockPos pos=helper.absolutePos(new BlockPos(2+3*(index%4),2,2+3*(index/4)));
        helper.getLevel().setBlock(pos.below(),heated?AllBlocks.BLAZE_BURNER.getDefaultState().setValue(BlazeBurnerBlock.HEAT_LEVEL,HeatLevel.KINDLED):Blocks.STONE.defaultBlockState(),3);
        helper.getLevel().setBlock(pos,AllBlocks.BASIN.getDefaultState().setValue(BasinBlock.FACING,Direction.DOWN),3);
        return (BasinBlockEntity)helper.getLevel().getBlockEntity(pos);
    }
    private static void fill(GameTestHelper helper,BasinBlockEntity basin,SpiceCatalog.SauceProfile profile,int water) {
        int slot=0;
        for(var entry:new TreeMap<>(profile.ingredientEquivalents()).entrySet()) {
            ItemStack stack=new ItemStack(CultivationContent.item(entry.getKey()),entry.getValue().intValue());
            helper.assertTrue(basin.getInputInventory().insertItem(slot++,stack,false).isEmpty(),"basin admits entire ingredient cost");
        }
        helper.assertTrue(basin.inputTank.getPrimaryHandler().fill(new FluidStack(Fluids.WATER,water),FluidAction.EXECUTE)==water,"basin admits exact water");
    }
    private static int itemCount(BasinBlockEntity basin) {
        int count=0;
        for(var inventory:basin.getInvs()) for(int i=0;i<inventory.getSlots();i++) count+=inventory.getStackInSlot(i).getCount();
        return count;
    }
    private static int output(BasinBlockEntity basin,net.minecraft.world.level.material.Fluid fluid) {
        var handler=basin.getTanks().getSecond().getCapability().orElseThrow(IllegalStateException::new);
        int total=0;
        for(int i=0;i<handler.getTanks();i++) if(handler.getFluidInTank(i).getFluid()==fluid) total+=handler.getFluidInTank(i).getAmount();
        return total;
    }
    @GameTest(template="empty",timeoutTicks=20)
    public static void allFourteenLoadedMixerTransactions(GameTestHelper helper) {
        int index=0;
        for(var profile:SpiceCatalog.sauces().values()) {
            MixingRecipe recipe=recipe(helper,profile.id());
            int expected=profile.ingredientEquivalents().values().stream().mapToInt(Double::intValue).sum();
            helper.assertTrue(recipe.getIngredients().size()==expected,"exact ingredient entries incl hot16: "+profile.id());
            helper.assertTrue(recipe.getFluidIngredients().size()==1 && recipe.getFluidIngredients().get(0).getRequiredAmount()==1000 && recipe.getFluidIngredients().get(0).test(new FluidStack(Fluids.WATER,1000)),"one1000mB water input");
            helper.assertTrue(recipe.getFluidResults().size()==1 && recipe.getFluidResults().get(0).getFluid()==SauceContent.fluid(profile.id()) && recipe.getFluidResults().get(0).getAmount()==1000,"fixed named1000mB result");
            helper.assertTrue(recipe.getRequiredHeat()==HeatCondition.HEATED && recipe.getProcessingDuration()==1200,"heat and declared processing duration");
            BasinBlockEntity basin=basin(helper,index++,true);
            fill(helper,basin,profile,1000);
            MixerLookup mixer=new MixerLookup(helper.getLevel(),basin.getBlockPos());
            helper.assertTrue(mixer.candidates().stream().anyMatch(r -> r.getId().equals(recipe.getId())),"actual mechanical mixer recipe lookup finds "+profile.id());
            helper.assertTrue(BasinRecipe.match(basin,recipe),"native basin preflight accepts exact costs");
            helper.assertTrue(itemCount(basin)==expected && basin.inputTank.getPrimaryHandler().getFluidAmount()==1000,"matching is side-effect free");
            helper.assertTrue(BasinRecipe.apply(basin,recipe),"native mixer transaction commits");
            helper.assertTrue(itemCount(basin)==0 && basin.inputTank.getPrimaryHandler().isEmpty(),"all and only declared costs consumed");
            helper.assertTrue(output(basin,SauceContent.fluid(profile.id()))==1000,"one exact batch emitted");
            helper.assertTrue(!BasinRecipe.apply(basin,recipe),"same inputs cannot commit twice");
        }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=20)
    public static void heatShortInputAndCapacityRejectAtomically(GameTestHelper helper) {
        var profile=SpiceCatalog.sauce("hot_chilli_sauce");
        var recipe=recipe(helper,profile.id());
        BasinBlockEntity cold=basin(helper,0,false);
        fill(helper,cold,profile,1000);
        helper.assertTrue(!BasinRecipe.match(cold,recipe) && !BasinRecipe.apply(cold,recipe),"cold basin cannot process heated sauce");
        helper.assertTrue(itemCount(cold)==16 && cold.inputTank.getPrimaryHandler().getFluidAmount()==1000,"cold refusal does not consume");
        BasinBlockEntity shortBatch=basin(helper,1,true);
        fill(helper,shortBatch,profile,999);
        helper.assertTrue(!BasinRecipe.match(shortBatch,recipe) && !BasinRecipe.apply(shortBatch,recipe),"999mB cannot round into a batch");
        helper.assertTrue(itemCount(shortBatch)==16 && shortBatch.inputTank.getPrimaryHandler().getFluidAmount()==999,"short water refusal atomic");
        shortBatch.inputTank.getPrimaryHandler().fill(new FluidStack(Fluids.WATER,1),FluidAction.EXECUTE);
        shortBatch.getInputInventory().extractItem(0,1,false);
        helper.assertTrue(!BasinRecipe.match(shortBatch,recipe) && !BasinRecipe.apply(shortBatch,recipe),"15chilli cannot make hot16 sauce");
        helper.assertTrue(itemCount(shortBatch)==15 && shortBatch.inputTank.getPrimaryHandler().getFluidAmount()==1000,"short chilli refusal atomic");
        BasinBlockEntity blocked=basin(helper,2,true);
        fill(helper,blocked,profile,1000);
        var output=blocked.getTanks().getSecond().getCapability().orElseThrow(IllegalStateException::new);
        int capacity=0;
        for(int tank=0;tank<output.getTanks();tank++) capacity+=output.getTankCapacity(tank);
        // Pinned basin has two1000mB output segments with enforceVariety():
        // fill two DISTINCT fluids through the native output API, never forceFill.
        helper.assertTrue(capacity==2000,"pinned two-segment output capacity");
        helper.assertTrue(blocked.acceptOutputs(List.of(),List.of(new FluidStack(Fluids.LAVA,1000),new FluidStack(SauceContent.fluid("garlic_sauce"),1000)),false),"native output API fills both distinct-fluid segments");
        helper.assertTrue(!BasinRecipe.match(blocked,recipe) && !BasinRecipe.apply(blocked,recipe),"blocked output cannot consume");
        helper.assertTrue(itemCount(blocked)==16 && blocked.inputTank.getPrimaryHandler().getFluidAmount()==1000 && output(blocked,Fluids.LAVA)==1000 && output(blocked,SauceContent.fluid("garlic_sauce"))==1000,"blocked transaction leaves all resources unchanged");
        helper.succeed();
    }
}
