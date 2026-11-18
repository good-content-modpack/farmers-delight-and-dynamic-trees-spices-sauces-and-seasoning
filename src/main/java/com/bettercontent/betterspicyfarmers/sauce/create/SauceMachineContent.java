package com.bettercontent.betterspicyfarmers.sauce.create;

import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Entire class is linked only from the Create-loaded branch. */
public final class SauceMachineContent {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, SauceContent.MOD);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, SauceContent.MOD);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, SauceContent.MOD);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, SauceContent.MOD);
    public static final RegistryObject<SauceMachineBlock> MAKER = BLOCKS.register("automatic_sauce_maker",
            () -> new SauceMachineBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).strength(4), false));
    public static final RegistryObject<SauceMachineBlock> SAUCER = BLOCKS.register("saucer",
            () -> new SauceMachineBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).strength(4), true));
    public static final RegistryObject<Item> MAKER_ITEM = ITEMS.register("automatic_sauce_maker", () -> new BlockItem(MAKER.get(), new Item.Properties()));
    public static final RegistryObject<Item> SAUCER_ITEM = ITEMS.register("saucer", () -> new BlockItem(SAUCER.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<SauceMachineEntity>> MAKER_ENTITY = ENTITIES.register("automatic_sauce_maker",
            () -> BlockEntityType.Builder.of(SauceMachineEntity::new, MAKER.get()).build(null));
    public static final RegistryObject<BlockEntityType<SauceMachineEntity>> SAUCER_ENTITY = ENTITIES.register("saucer",
            () -> BlockEntityType.Builder.of(SauceMachineEntity::new, SAUCER.get()).build(null));
    public static final RegistryObject<MenuType<SauceMachineMenu>> MAKER_MENU = MENUS.register("automatic_sauce_maker",
            () -> IForgeMenuType.create((id, inv, buf) -> new SauceMachineMenu(id, inv, buf.readBlockPos(), false)));
    public static final RegistryObject<MenuType<SauceMachineMenu>> SAUCER_MENU = MENUS.register("saucer",
            () -> IForgeMenuType.create((id, inv, buf) -> new SauceMachineMenu(id, inv, buf.readBlockPos(), true)));
    private SauceMachineContent() {}
    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); MENUS.register(bus); }
}
