package com.bettercontent.betterspicyfarmers.tree;

import com.bettercontent.betterspicyfarmers.cultivation.CultivationContent;
import com.ferreusveritas.dynamictrees.api.TreeRegistry;
import com.ferreusveritas.dynamictrees.systems.fruit.Fruit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Behavioral native fixtures, NOT evidence of natural generation / seasonal qualification.
 * The small branch/root/canopy are explicit setup; tests use actual registered DT objects,
 * block callbacks, player interactions, item entities and root preservation, never source strings.
 */
@GameTestHolder(TreeContent.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TreeNativeGameTests {
    private static final BlockPos TRUNK = new BlockPos(4, 2, 4);
    private static final BlockPos SHOOT = TRUNK.east();
    private static final BlockPos FRUIT = new BlockPos(3, 3, 3);
    private static BlockHitResult hit(BlockPos absolute) { return new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false); }
    private static void stool(GameTestHelper h) {
        var species = TreeRegistry.findSpecies(TreeContent.id("cinnamon"));
        h.assertTrue(species instanceof CinnamonSpecies, "Cinnamon must resolve custom native DT species");
        h.setBlock(TRUNK.below(), Blocks.DIRT);
        h.assertTrue(species.placeRootyDirtBlock(h.getLevel(), h.absolutePos(TRUNK.below()), 15), "Native root soil placement failed");
        var branch = species.getFamily().getBranch().orElseThrow();
        branch.setRadius(h.getLevel(), h.absolutePos(TRUNK), 4, Direction.DOWN);
        h.setBlock(SHOOT.below(), Blocks.DIRT);
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void cinnamon_cut_is_consumed_and_native_stool_survives(GameTestHelper h) {
        stool(h);
        var block = TreeContent.CINNAMON_SHOOT.get();
        var mature = block.defaultBlockState().setValue(CinnamonShootBlock.AGE, 3);
        h.setBlock(SHOOT, mature);
        var player = h.makeMockPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        var rootBefore = h.getBlockState(TRUNK.below());
        var trunkBefore = h.getBlockState(TRUNK);
        block.use(mature, h.getLevel(), h.absolutePos(SHOOT), player, InteractionHand.MAIN_HAND, hit(h.absolutePos(SHOOT)));
        h.assertBlockPresent(Blocks.AIR, SHOOT);
        h.assertTrue(h.getBlockState(TRUNK).equals(trunkBefore), "Harvest changed the DT trunk");
        h.assertTrue(h.getBlockState(TRUNK.below()).equals(rootBefore), "Harvest killed native live stool");
        h.assertItemEntityCountIs(CultivationContent.item("cinnamon_bark"), SHOOT, 2, 2);
        block.use(mature, h.getLevel(), h.absolutePos(SHOOT), player, InteractionHand.MAIN_HAND, hit(h.absolutePos(SHOOT)));
        h.assertItemEntityCountIs(CultivationContent.item("cinnamon_bark"), SHOOT, 2, 2);
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void cinnamon_shoot_requires_real_living_native_stool(GameTestHelper h) {
        h.setBlock(SHOOT.below(), Blocks.DIRT);
        h.setBlock(TRUNK, TreeContent.CINNAMON_LOG.get());
        var block = TreeContent.CINNAMON_SHOOT.get();
        h.assertFalse(block.canSurvive(block.defaultBlockState(), h.getLevel(), h.absolutePos(SHOOT)), "Static log admitted fake tree");
        stool(h);
        h.assertTrue(block.canSurvive(block.defaultBlockState(), h.getLevel(), h.absolutePos(SHOOT)), "Live native stool rejected");
        h.setBlock(TRUNK, Blocks.AIR);
        h.assertFalse(CinnamonShootBlock.liveStool(h.getLevel(), h.absolutePos(SHOOT)), "Removed trunk left renewable stool");
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void fakeplayer_native_use_cuts_only_once(GameTestHelper h) {
        stool(h);
        var block = TreeContent.CINNAMON_SHOOT.get();
        h.setBlock(SHOOT, block.defaultBlockState().setValue(CinnamonShootBlock.AGE, 3));
        // A fresh profile per invocation prevents cross-module/tick inventory and game-mode sharing.
        var fake = net.minecraftforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "bsf_tree_cut"));
        var heldBefore = fake.getItemInHand(InteractionHand.MAIN_HAND).copy();
        try {
            fake.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
            fake.gameMode.useItemOn(fake, h.getLevel(), fake.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND, hit(h.absolutePos(SHOOT)));
            h.assertBlockPresent(Blocks.AIR, SHOOT);
            h.assertItemEntityCountIs(CultivationContent.item("cinnamon_bark"), SHOOT, 2, 2);
            fake.gameMode.useItemOn(fake, h.getLevel(), fake.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND, hit(h.absolutePos(SHOOT)));
            h.assertItemEntityCountIs(CultivationContent.item("cinnamon_bark"), SHOOT, 2, 2);
        } finally { fake.setItemInHand(InteractionHand.MAIN_HAND, heldBefore); }
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unsupported_shoot_bonemeal_cannot_create_harvest(GameTestHelper h) {
        h.setBlock(SHOOT.below(), Blocks.DIRT);
        var block = TreeContent.CINNAMON_SHOOT.get();
        var young = block.defaultBlockState();
        h.setBlock(SHOOT, young);
        h.assertFalse(block.isValidBonemealTarget(h.getLevel(), h.absolutePos(SHOOT), young, false), "Unsupported shoot accepts bonemeal");
        block.performBonemeal(h.getLevel(), h.getLevel().random, h.absolutePos(SHOOT), young);
        h.assertBlockProperty(SHOOT, CinnamonShootBlock.AGE, 0);
        block.randomTick(h.getBlockState(SHOOT), h.getLevel(), h.absolutePos(SHOOT), h.getLevel().random);
        h.assertBlockPresent(Blocks.AIR, SHOOT);
        h.assertItemEntityNotPresent(CultivationContent.item("cinnamon_bark"), SHOOT, 2);
        h.succeed();
    }
    private static CloveFruitBlock fruit(GameTestHelper h, int age) {
        h.assertTrue(TreeRegistry.findSpecies(TreeContent.id("clove")) instanceof SpiceTreeSpecies, "Clove is not native custom DT species");
        var f = Fruit.REGISTRY.get(TreeContent.id("clove_fruit"));
        h.assertTrue(f.getBlock() instanceof CloveFruitBlock, "Wrong native Fruit type");
        var species = TreeRegistry.findSpecies(TreeContent.id("clove"));
        var canopy = species.getLeavesProperties().getDynamicLeavesBlock().orElseThrow();
        h.setBlock(FRUIT.above(), canopy.defaultBlockState());
        var block = (CloveFruitBlock) f.getBlock();
        h.setBlock(FRUIT, block.defaultBlockState().setValue(f.getAgeProperty(), age));
        return block;
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void clove_unopened_buds_pay_spice_but_no_propagation(GameTestHelper h) {
        var block = fruit(h, 1);
        h.useBlock(FRUIT, h.makeMockPlayer());
        h.assertBlockPresent(Blocks.AIR, FRUIT);
        h.assertItemEntityCountIs(CultivationContent.item("cloves"), FRUIT, 2, 2);
        h.assertItemEntityNotPresent(TreeRegistry.findSpecies(TreeContent.id("clove")).getSeedStack(1).getItem(), FRUIT, 2);
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void clove_open_flowers_are_not_spice(GameTestHelper h) {
        var block = fruit(h, 2);
        h.useBlock(FRUIT, h.makeMockPlayer());
        h.assertBlockPresent(block, FRUIT);
        h.assertItemEntityNotPresent(CultivationContent.item("cloves"), FRUIT, 2);
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void native_leaf_items_and_shears_silk_drops_are_registered(GameTestHelper h) {
        for (String tree : new String[]{"cinnamon", "clove"}) {
            var species = TreeRegistry.findSpecies(TreeContent.id(tree));
            h.setBlock(TRUNK.below(), Blocks.DIRT);
            h.assertTrue(species.placeRootyDirtBlock(h.getLevel(), h.absolutePos(TRUNK.below()), 15), "Root setup failed");
            species.getFamily().getBranch().orElseThrow().setRadius(h.getLevel(), h.absolutePos(TRUNK), 4, Direction.DOWN);
            var leaves = species.getLeavesProperties();
            var dynamic = leaves.getDynamicLeavesBlock().orElseThrow();
            var primitive = leaves.getPrimitiveLeavesBlock().orElseThrow();
            var dynamicId = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(dynamic);
            h.assertTrue(TreeContent.id(tree + "_leaves").equals(dynamicId), "Native dynamic leaf block ID mismatch: " + dynamicId);
            var tableId = leaves.getBlockLootTableName();
            h.assertTrue(TreeContent.id("blocks/" + tree + "_leaves").equals(tableId), "Native dynamic leaf BLOCK loot path mismatch: " + tableId);
            var registeredTable = h.getLevel().getServer().getLootData().getLootTable(tableId);
            h.assertTrue(registeredTable != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "Native dynamic leaf BLOCK loot table is missing: " + tableId);
            h.assertFalse(dynamic.asItem() == Items.AIR, "IW dynamic leaf item missing: " + tree);
            h.assertFalse(primitive.asItem() == Items.AIR, "Native sheared primitive leaf item missing: " + tree);
            h.assertTrue(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(dynamic.asItem()).equals(TreeContent.id(tree + "_leaves")), "IW generated dynamic leaf loot item ID mismatch");
            var leafPos = TRUNK.above();
            var state = leaves.getDynamicLeavesState(4);
            h.setBlock(leafPos, state);
            var sheared = dynamic.onSheared(h.makeMockPlayer(), new ItemStack(Items.SHEARS), h.getLevel(), h.absolutePos(leafPos), 0);
            h.assertTrue(sheared.size() == 1 && sheared.get(0).is(primitive.asItem()) && sheared.get(0).getCount() == 1, "Native shearing lost or duplicated leaf item");
            var silk = new ItemStack(Items.IRON_AXE);
            silk.enchant(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH, 1);
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(h.getLevel())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(h.absolutePos(leafPos)))
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, silk);
            var silkDrops = dynamic.getDrops(state, params);
            h.assertTrue(silkDrops.size() == 1 && silkDrops.get(0).is(primitive.asItem()) && silkDrops.get(0).getCount() == 1, "Native silk leaf drops missing/duplicated or contaminated by seed route: tree=" + tree + ", block=" + dynamicId + ", table=" + tableId + ", drops=" + silkDrops.stream().map(s -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem()) + "x" + s.getCount()).toList());
            var ordinaryParams = new net.minecraft.world.level.storage.loot.LootParams.Builder(h.getLevel())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(h.absolutePos(leafPos)))
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, ItemStack.EMPTY);
            var ordinaryDrops = dynamic.getDrops(state, ordinaryParams);
            h.assertTrue(ordinaryDrops.stream().noneMatch(s -> s.is(primitive.asItem())), "Ordinary leaf breaking fabricated silk/shears harvest: tree=" + tree + ", drops=" + ordinaryDrops);
            if (tree.equals("clove")) h.assertTrue(ordinaryDrops.isEmpty(), "Ordinary clove leaf breaking bypassed propagation choice or paid sticks: " + ordinaryDrops);
            h.setBlock(leafPos, Blocks.AIR);
            h.setBlock(TRUNK, Blocks.AIR);
        }
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void clove_ripe_fruit_pays_native_seed_but_no_spice(GameTestHelper h) {
        fruit(h, 3);
        h.useBlock(FRUIT, h.makeMockPlayer());
        h.assertBlockPresent(Blocks.AIR, FRUIT);
        h.assertItemEntityCountIs(TreeRegistry.findSpecies(TreeContent.id("clove")).getSeedStack(1).getItem(), FRUIT, 2, 1);
        h.assertItemEntityNotPresent(CultivationContent.item("cloves"), FRUIT, 2);
        h.succeed();
    }
}
