package com.goodcontent.spicesandseasoning.cultivation;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class CultivationContent {
    public static final String MOD_ID="spices_and_seasoning";
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,MOD_ID);
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,MOD_ID);
    private static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES=DeferredRegister.create(ForgeRegistries.FEATURES,MOD_ID);
    public static final RegistryObject<net.minecraft.world.level.levelgen.feature.Feature<?>> WILD_SPICE=FEATURES.register("wild_spice",WildSpiceFeature::new);
    private static final Map<String,RegistryObject<Item>> INGREDIENTS=new LinkedHashMap<>();
    private static final Map<String,RegistryObject<Block>> PLANTS=new LinkedHashMap<>();
    private static final Map<String,String> PLANTING=new LinkedHashMap<>();
    static {
        for(PlantKind kind:PlantKind.values()) {
            PLANTS.put(kind.id+"_plant",BLOCKS.register(kind.id+"_plant",()->new SpicePlantBlock(kind)));
            PLANTING.put(kind.propagule,kind.id+"_plant");
        }
        for(String id:new String[]{"chilli","green_chilli","black_pepper","wasabi","horseradish","mustard_seeds","ginger","garlic","onion","sichuan_pepper_husks","cinnamon_bark","cloves",
            "chilli_seeds","pepper_berries","pepper_spikes","wasabi_offset","horseradish_crown","wasabi_leaves","mustard_leaves","garlic_clove","uncured_garlic","onion_seeds","sichuan_pepper_seeds","sichuan_pepper_fruit",
            "spice_mortar","spice_grater","spice_knife","chopped_chilli","ground_black_pepper","grated_wasabi","grated_horseradish","crushed_mustard","wet_mustard","chopped_ginger","chopped_garlic","chopped_onion","ground_sichuan_pepper","ground_cinnamon","ground_cloves"}) {
            INGREDIENTS.put(id,ITEMS.register(id,()->makeItem(id)));
        }
    }
    private static Item makeItem(String id) {
        Item.Properties props=new Item.Properties();
        if(java.util.Set.of("chilli","green_chilli","wasabi","horseradish","ginger","garlic","onion","wasabi_leaves","mustard_leaves").contains(id))
            props.food(new FoodProperties.Builder().nutrition(1).saturationMod(0.1f).build());
        if(PLANTING.containsKey(id)) return new PlantingItem((SpicePlantBlock)block(PLANTING.get(id)),props);
        if(id.equals("sichuan_pepper_fruit")) return new HuskFruitItem(props);
        if(id.equals("spice_mortar") || id.equals("spice_grater") || id.equals("spice_knife")) return new PreparationToolItem(props.durability(128));
        return new Item(props);
    }
    private static final class PlantingItem extends ItemNameBlockItem {
        private final PlantKind kind;
        PlantingItem(SpicePlantBlock plant,Properties props) { super(plant,props); kind=plant.kind; }
        @Override protected boolean canPlace(net.minecraft.world.item.context.BlockPlaceContext context,
                                            net.minecraft.world.level.block.state.BlockState state) {
            if (kind == PlantKind.BLACK_PEPPER
                    && !SpicePlantBlock.rootSoil(context.getLevel().getBlockState(context.getClickedPos().below()))) return false;
            return super.canPlace(context, state);
        }
        @Override public void appendHoverText(ItemStack stack,net.minecraft.world.level.Level level,
            java.util.List<net.minecraft.network.chat.Component> tooltip,TooltipFlag flag) {
            super.appendHoverText(stack,level,tooltip,flag);
            tooltip.add(net.minecraft.network.chat.Component.translatable("cultivation.spices_and_seasoning.requirements."+kind.id));
        }
    }
    private static final class PreparationToolItem extends Item {
        PreparationToolItem(Properties props) { super(props); }
        @Override public boolean hasCraftingRemainingItem(ItemStack stack) { return true; }
        @Override public ItemStack getCraftingRemainingItem(ItemStack stack) {
            if(stack.getDamageValue()+1>=stack.getMaxDamage()) return ItemStack.EMPTY;
            ItemStack tool=stack.copy();tool.setCount(1);tool.setDamageValue(stack.getDamageValue()+1);return tool;
        }
    }
    private static final class HuskFruitItem extends Item {
        HuskFruitItem(Properties props) { super(props); }
        @Override public boolean hasCraftingRemainingItem(ItemStack stack) { return true; }
        @Override public ItemStack getCraftingRemainingItem(ItemStack stack) { return new ItemStack(item("sichuan_pepper_seeds")); }
    }
    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); FEATURES.register(bus); }
    public static Item item(String path) {
        RegistryObject<Item> item=INGREDIENTS.get(path);
        if(item==null) throw new IllegalArgumentException("Unknown cultivation item: "+path);
        return item.get();
    }
    public static Block block(String path) {
        RegistryObject<Block> block=PLANTS.get(path);
        if(block==null) throw new IllegalArgumentException("Unknown cultivation block: "+path);
        return block.get();
    }
    private CultivationContent() {}
}
