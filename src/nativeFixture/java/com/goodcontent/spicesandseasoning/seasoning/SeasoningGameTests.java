package com.goodcontent.spicesandseasoning.seasoning;

import com.goodcontent.spicesandseasoning.api.*;
import com.goodcontent.spicesandseasoning.sauce.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.*;
import vectorwing.farmersdelight.common.block.FeastBlock;
import vectorwing.farmersdelight.common.registry.ModBlocks;
import java.util.*;

/** Native behavior fixtures; authored separately from pure tests, not qualification claims. */
@GameTestHolder("spices_and_seasoning")
@PrefixGameTestTemplate(false)
public final class SeasoningGameTests {
    private static CraftingContainer grid() {
        return new TransientCraftingContainer(new AbstractContainerMenu(null,0) {
            @Override public ItemStack quickMoveStack(Player player,int index) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(Player player) { return true; }
        },3,3);
    }
    private static SeasoningRecipe recipe() { return new SeasoningRecipe(new ResourceLocation("spices_and_seasoning:test"),CraftingBookCategory.MISC); }
    @GameTest(template="empty",timeoutTicks=10)
    public static void authoritativePreparedAndPropagationResolver(GameTestHelper h) {
        var root=com.goodcontent.spicesandseasoning.cultivation.CultivationContent.item("chilli");
        var half=com.goodcontent.spicesandseasoning.cultivation.CultivationContent.item("chopped_chilli");
        h.assertTrue(Math.abs(SpiceApi.resolveUnits(null,new ItemStack(root))-SpiceCatalog.units("chilli"))<1e-9,"canonical root authoritative");
        h.assertTrue(Math.abs(2*SpiceApi.resolveUnits(null,new ItemStack(half))-SpiceCatalog.units("chilli"))<1e-9,"two prepared halves conserve whole root");
        var clove=com.goodcontent.spicesandseasoning.cultivation.CultivationContent.item("garlic_clove");
        h.assertTrue(Math.abs(4*SpiceApi.resolveUnits(null,new ItemStack(clove))-SpiceCatalog.units("garlic"))<1e-9,"four garlic cloves conserve canonical bulb");
        h.assertTrue(SpiceApi.resolveUnits(null,new ItemStack(com.goodcontent.spicesandseasoning.cultivation.CultivationContent.item("chilli_seeds")))==0,"propagation not guessed spicy");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=10)
    public static void exactCraftingAndStackConservation(GameTestHelper h) {
        CraftingContainer grid=grid(); ItemStack food=new ItemStack(Items.MUSHROOM_STEW,1);
        food.setHoverName(net.minecraft.network.chat.Component.literal("Preserved name")); food.getOrCreateTag().putString("unrelated","preserve");
        grid.setItem(0,food); grid.setItem(4,SauceBottleItem.full(NativeSauces.named("chilli_sauce"),16));
        var recipe=recipe(); h.assertTrue(recipe.matches(grid,h.getLevel()),"valid dose recipe");
        ItemStack output=recipe.assemble(grid,h.getLevel().registryAccess());
        h.assertTrue(output.is(Items.MUSHROOM_STEW) && output.getCount()==1,"same item nutrition/vessel");
        h.assertTrue(output.getHoverName().getString().equals("Preserved name") && output.getTag().getString("unrelated").equals("preserve"),"preserve unrelated data/name");
        h.assertTrue(!food.getOrCreateTag().contains(SeasoningNbt.KEY),"assemble does not mutate input");
        var rest=recipe.getRemainingItems(grid);
        h.assertTrue(rest.get(0).isEmpty(),"food vessel not returned at seasoning time");
        h.assertTrue(SauceBottleItem.read(rest.get(4)).orElseThrow().remainingDoses()==4,"one physical bottle has four splashes remaining");
        h.assertTrue(grid.getItem(4).getCount()==16,"neighboring fifteen bottles are not mutated");
        ItemStack stacked=new ItemStack(Items.BREAD,64); grid.setItem(0,stacked);
        ItemStack seasoned=recipe.assemble(grid,h.getLevel().registryAccess());
        h.assertTrue(stacked.getCount()==64 && seasoned.getCount()==1,"one food unit not whole stack");
        h.assertTrue(!ItemStack.isSameItemSameTags(stacked,seasoned),"different seasoning cannot merge");
        grid.setItem(4,SauceBottleItem.create(NativeSauces.named("chilli_sauce"),1,1));
        h.assertTrue(recipe.getRemainingItems(grid).get(4).is(Items.GLASS_BOTTLE),"exact final glass bottle once");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=10)
    public static void emiExamplesUseActualOneToFiveBottleRemaindersAndPlacedFood(GameTestHelper h) {
        Item[] foods = {Items.BREAD, Items.CAKE, ModBlocks.APPLE_PIE.get().asItem(),
                ModBlocks.ROAST_CHICKEN_BLOCK.get().asItem()};
        for (Item item : foods) for (int doses = 1; doses <= 5; doses++) {
            ItemStack food = new ItemStack(item);
            h.assertTrue(food.isEdible() || PlacedFoodAdapters.isSupportedItem(food), "real supported EMI food family");
            ItemStack bottle = SauceBottleItem.create(NativeSauces.named("chilli_sauce"), doses, 1);
            CraftingContainer grid = grid(); grid.setItem(0, food); grid.setItem(1, bottle);
            var recipe = recipe();
            h.assertTrue(recipe.matches(grid, h.getLevel()), "EMI example matches native seasoning recipe");
            h.assertTrue(!recipe.assemble(grid, h.getLevel().registryAccess()).isEmpty(), "native produced food");
            ItemStack rest = recipe.getRemainingItems(grid).get(1);
            if (doses == 1) h.assertTrue(rest.is(Items.GLASS_BOTTLE), "last splash returns glass");
            else h.assertTrue(SauceBottleItem.read(rest).orElseThrow().remainingDoses() == doses - 1,
                    "native partial remainder conserves splashes");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=10)
    public static void repeatedMixedDoseAndInvalidMetadata(GameTestHelper h) {
        CraftingContainer grid=grid(); grid.setItem(0,new ItemStack(Items.BREAD));
        for(int i=0;i<5;i++) {
            grid.setItem(4,SauceBottleItem.full(NativeSauces.named(i%2==0?"chilli_sauce":"garlic_sauce"),1));
            h.assertTrue(recipe().matches(grid,h.getLevel()),"dose fits"); grid.setItem(0,recipe().assemble(grid,h.getLevel().registryAccess()));
        }
        h.assertTrue(!recipe().matches(grid,h.getLevel()),"sixth dose rejected");
        double units=SpiceApi.resolveUnits(null,grid.getItem(0));
        h.assertTrue(Math.abs(units-(150*SpiceCatalog.sauce("chilli_sauce").unitsPerMb()+100*SpiceCatalog.sauce("garlic_sauce").unitsPerMb()))<1e-9,"shared exact mixed resolver");
        CompoundTag bad=grid.getItem(0).getOrCreateTag().getCompound(SeasoningNbt.KEY); bad.putInt("v",99);
        h.assertTrue(SeasoningNbt.read(grid.getItem(0)).isEmpty() && !recipe().matches(grid,h.getLevel()),"unknown owned version cannot be overwritten");
        h.assertTrue(Double.isFinite(SpiceApi.resolveUnits(null,grid.getItem(0))),"malformed NBT never nonfinite");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=10)
    public static void nativePlacedFeastExtractionAndPersistence(GameTestHelper h) {
        BlockPos pos=h.absolutePos(new BlockPos(2,2,2)); var level=h.getLevel();
        level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
        Block block=ModBlocks.ROAST_CHICKEN_BLOCK.get(); var state=block.defaultBlockState(); level.setBlock(pos,state,3);
        ItemStack whole=new ItemStack(block.asItem()); SeasoningNbt.write(whole,NativeSauces.dose("chilli_sauce",50));
        var player=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"SpiceFeast")); player.getInventory().clearContent(); player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BOWL));
        block.setPlacedBy(level,pos,state,player,whole); // Actual native placement persistence hook.
        int portions=PlacedFoodAdapters.remaining(state); h.assertTrue(portions==4,"native FD feast family");
        CompoundTag saved=PlacedSeasoningData.get(level).save(new CompoundTag());
        h.assertTrue(PlacedSeasoningData.load(saved).find(pos,state,portions).orElseThrow().dose().totalMb()==50,"save/reload exact ledger");
        var result=player.gameMode.useItemOn(player,level,player.getItemInHand(InteractionHand.MAIN_HAND),InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
        h.assertTrue(result.consumesAction(),"real native bowl extraction");
        ItemStack serving=player.getItemInHand(InteractionHand.MAIN_HAND);
        h.assertTrue(SeasoningNbt.read(serving).orElseThrow().totalMb()==12,"first portion floor50/4");
        var after=level.getBlockState(pos);
        h.assertTrue(PlacedSeasoningData.get(level).find(pos,after,3).orElseThrow().dose().totalMb()==38,"38mB remains over three portions");
        level.setBlock(pos,Blocks.STONE.defaultBlockState(),3);
        h.assertTrue(PlacedSeasoningData.get(level).find(pos,state,4).isEmpty(),"actual replacement clears stale ledger"); h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=10)
    public static void unknownServingDataCannotBeOverwritten(GameTestHelper h) {
        BlockPos pos=h.absolutePos(new BlockPos(2,2,2));
        var state=Blocks.CAKE.defaultBlockState();
        var paid=new PortionLedger(7,NativeSauces.dose("chilli_sauce",50));
        var valid=new PlacedSeasoningData(); valid.put(pos,state,paid);
        var latest=valid.save(new CompoundTag());
        var future=latest.copy(); future.putInt("v",2); future.putString("unrecognized","must survive");
        var damaged=latest.copy(); damaged.putInt("entries",1);
        for (var raw : java.util.List.of(future,damaged)) {
            var loaded=PlacedSeasoningData.load(raw);
            loaded.clear(pos);
            loaded.put(pos.east(),state,paid);
            loaded.consume(pos,state,7);
            h.assertTrue(!loaded.isDirty() && loaded.find(pos.east(),state,7).isEmpty()
                    && loaded.save(new CompoundTag()).equals(raw),"unknown data stays opaque, write-disabled and byte-equivalent in NBT");
        }
        h.assertTrue(PlacedSeasoningData.load(latest).find(pos,state,7).orElseThrow().dose().totalMb()==50,
                "previous valid v1 schema remains readable");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=10)
    public static void nativePlayerBreakClearsPlacedCakeAndFeast(GameTestHelper h) {
        var level=h.getLevel();
        var player=FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"SpiceBreak"));
        Block[] foods={Blocks.CAKE,ModBlocks.ROAST_CHICKEN_BLOCK.get()};
        for(int i=0;i<foods.length;i++) {
            BlockPos pos=h.absolutePos(new BlockPos(2+i*3,2,5));
            level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
            Block block=foods[i]; var state=block.defaultBlockState(); level.setBlock(pos,state,3);
            ItemStack whole=new ItemStack(block.asItem()); SeasoningNbt.write(whole,NativeSauces.dose("chilli_sauce",50));
            block.setPlacedBy(level,pos,state,player,whole);
            int portions=PlacedFoodAdapters.remaining(state);
            h.assertTrue(PlacedSeasoningData.get(level).find(pos,state,portions).isPresent(),"actual placement hook persisted native family");
            h.assertTrue(player.gameMode.destroyBlock(pos),"actual native player break accepted");
            h.assertTrue(level.getBlockState(pos).isAir(),"native break removed placed food");
            h.assertTrue(PlacedSeasoningData.get(level).find(pos,state,portions).isEmpty(),"state dispatch cleared ledger before native removal override");
        }
        h.succeed();
    }
}
