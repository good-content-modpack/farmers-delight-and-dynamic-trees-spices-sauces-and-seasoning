package com.bettercontent.betterspicyfarmers.sauce;

import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Bottled sauce is an item, not a world fluid or an item fluid capability. */
public final class SauceContent {
    public static final String MOD = "better_spicy_farmers";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD);
    public static final RegistryObject<SauceBottleItem> BOTTLE = ITEMS.register("sauce_bottle", SauceBottleItem::new);
    private SauceContent() {}
    public static void register(IEventBus bus) { ITEMS.register(bus); }
}
