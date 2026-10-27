package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

public final class KettleContent {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS,SauceContent.MOD);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS,SauceContent.MOD);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,SauceContent.MOD);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES,SauceContent.MOD);
    public static final RegistryObject<KettleBlock> KETTLE = BLOCKS.register("kettle", () -> new KettleBlock(BlockBehaviour.Properties.copy(Blocks.CAULDRON).strength(3.5f)));
    public static final RegistryObject<Item> KETTLE_ITEM = ITEMS.register("kettle", () -> new BlockItem(KETTLE.get(),new Item.Properties()));
    public static final RegistryObject<Item> RECOVERY = ITEMS.register("kettle_recovery_flask", RecoveryFlaskItem::new);
    public static final RegistryObject<BlockEntityType<KettleBlockEntity>> ENTITY = ENTITIES.register("kettle", () -> BlockEntityType.Builder.of(KettleBlockEntity::new,KETTLE.get()).build(null));
    public static final RegistryObject<MenuType<KettleMenu>> MENU = MENUS.register("kettle", () -> IForgeMenuType.create((id,inv,buf) -> new KettleMenu(id,inv,buf.readBlockPos())));
    private KettleContent() {}
    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); MENUS.register(bus); }
}
