package com.bettercontent.betterspicyfarmers.tree;

import com.ferreusveritas.dynamictrees.api.registry.RegistryHandler;
import com.ferreusveritas.dynamictrees.api.registry.TypeRegistryEvent;
import com.ferreusveritas.dynamictrees.api.registry.TypedRegistry;
import com.ferreusveritas.dynamictrees.systems.fruit.Fruit;
import com.ferreusveritas.dynamictrees.tree.species.Species;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Native DT resources generate the branches, dynamic leaves, seeds and saplings. */
public final class TreeContent {
    public static final String MOD_ID = "better_spicy_farmers";
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final RegistryObject<CinnamonShootBlock> CINNAMON_SHOOT = BLOCKS.register("cinnamon_shoot", CinnamonShootBlock::new);
    // Primitive blocks are DT's volume-proportional felling products / leaf appearance sources, not static trees.
    public static final RegistryObject<Block> CINNAMON_LOG = BLOCKS.register("cinnamon_log", () -> new RotatedPillarBlock(BlockBehaviour.Properties.copy(Blocks.JUNGLE_LOG)));
    public static final RegistryObject<Block> CLOVE_LOG = BLOCKS.register("clove_log", () -> new RotatedPillarBlock(BlockBehaviour.Properties.copy(Blocks.JUNGLE_LOG)));
    public static final RegistryObject<Block> CINNAMON_LEAVES = BLOCKS.register("cinnamon_primitive_leaves", () -> new LeavesBlock(BlockBehaviour.Properties.copy(Blocks.JUNGLE_LEAVES)));
    public static final RegistryObject<Block> CLOVE_LEAVES = BLOCKS.register("clove_primitive_leaves", () -> new LeavesBlock(BlockBehaviour.Properties.copy(Blocks.JUNGLE_LEAVES)));
    static {
        ITEMS.register("cinnamon_log", () -> new BlockItem(CINNAMON_LOG.get(), new Item.Properties()));
        ITEMS.register("clove_log", () -> new BlockItem(CLOVE_LOG.get(), new Item.Properties()));
        ITEMS.register("cinnamon_primitive_leaves", () -> new BlockItem(CINNAMON_LEAVES.get(), new Item.Properties()));
        ITEMS.register("clove_primitive_leaves", () -> new BlockItem(CLOVE_LEAVES.get(), new Item.Properties()));
        // IW/Moonlight derives loot item IDs from dynamic leaf BLOCK registry names.
        // Also register real native-leaf BlockItems; never alias a second item onto the primitive block.
        ITEMS.register("cinnamon_leaves", () -> dynamicLeavesItem("cinnamon"));
        ITEMS.register("clove_leaves", () -> dynamicLeavesItem("clove"));
    }
    private static BlockItem dynamicLeavesItem(String tree) {
        var leaves = com.ferreusveritas.dynamictrees.block.leaves.LeavesProperties.REGISTRY.get(id(tree));
        return new BlockItem(leaves.getDynamicLeavesBlock().orElseThrow(), new Item.Properties());
    }
    private TreeContent() {}
    public static ResourceLocation id(String path) { return new ResourceLocation(MOD_ID, path); }
    public static void register(IEventBus bus) {
        RegistryHandler.setup(MOD_ID);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(TreeInformation::tooltip);
        bus.addGenericListener(Species.class, TreeContent::speciesTypes);
        bus.addGenericListener(Fruit.class, TreeContent::fruitTypes);
    }
    private static void speciesTypes(TypeRegistryEvent<Species> event) {
        event.registerType(id("cinnamon"), Species.createDefaultType(CinnamonSpecies::new));
        event.registerType(id("clove"), Species.createDefaultType(SpiceTreeSpecies::new));
    }
    private static void fruitTypes(TypeRegistryEvent<Fruit> event) {
        event.registerType(id("clove"), TypedRegistry.newType(CloveFruit::new));
    }
}
