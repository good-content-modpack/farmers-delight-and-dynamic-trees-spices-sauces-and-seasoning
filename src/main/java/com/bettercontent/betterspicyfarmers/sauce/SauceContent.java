package com.bettercontent.betterspicyfarmers.sauce;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.*;
import net.minecraftforge.registries.*;

/** One registry identity and one catalog composition per named sauce. */
public final class SauceContent {
    public static final String MOD = "better_spicy_farmers", MIXED = "mixture_sauce";
    private static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, MOD);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, MOD);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MOD);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD);
    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();
    private static final class Entry {
        final RegistryObject<FluidType> type;
        final RegistryObject<FlowingFluid> source, flowing;
        final RegistryObject<LiquidBlock> block;
        final RegistryObject<Item> bucket, bottle;
        Entry(String id) {
            type = TYPES.register(id, () -> new FluidType(FluidType.Properties.create().density(1200).viscosity(1800).canConvertToSource(false)) {
                @Override public net.minecraft.world.level.block.state.BlockState getBlockForFluidState(
                        net.minecraft.world.level.BlockAndTintGetter level, net.minecraft.core.BlockPos pos,
                        FluidState state) {
                    // A world fluid block has no per-batch NBT. Forge's fluid placement
                    // checks the FluidType block state; refuse mixture placement there.
                    return MIXED.equals(id) ? Blocks.AIR.defaultBlockState() : super.getBlockForFluidState(level, pos, state);
                }
                @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions() {
                        @Override public ResourceLocation getStillTexture() { return texture(id,false); }
                        @Override public ResourceLocation getFlowingTexture() { return texture(id,true); }
                    });
                }
            });
            source = FLUIDS.register(id, () -> new ForgeFlowingFluid.Source(properties()));
            flowing = FLUIDS.register("flowing_" + id, () -> new ForgeFlowingFluid.Flowing(properties()));
            block = BLOCKS.register(id, () -> new LiquidBlock(source, BlockBehaviour.Properties.copy(Blocks.WATER).noLootTable()));
            // A world bucket cannot store FluidStack NBT. Never expose one for mixtures.
            bucket = id.equals(MIXED) ? null : ITEMS.register(id + "_bucket", () -> new BucketItem(source, new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));
            bottle = ITEMS.register(id + "_bottle", () -> new SauceBottleItem(id));
        }
        ForgeFlowingFluid.Properties properties() {
            var properties = new ForgeFlowingFluid.Properties(type, () -> source.get(), () -> flowing.get())
                    .block(() -> block.get()).tickRate(10).levelDecreasePerBlock(2);
            return bucket == null ? properties : properties.bucket(() -> bucket.get());
        }
    }
    static {
        for (String id : SpiceCatalog.sauces().keySet()) ENTRIES.put(id, new Entry(id));
        ENTRIES.put(MIXED, new Entry(MIXED));
    }
    private SauceContent() {}
    public static void register(IEventBus bus) { TYPES.register(bus); FLUIDS.register(bus); BLOCKS.register(bus); ITEMS.register(bus); }
    public static Fluid fluid(String id) { return entry(id).source.get(); }
    public static Fluid flowing(String id) { return entry(id).flowing.get(); }
    public static Item bottle(String id) { return entry(id).bottle.get(); }
    public static Item bucket(String id) {
        if (MIXED.equals(id)) throw new IllegalArgumentException("Mixtures cannot be placed in NBT-less world buckets");
        return entry(id).bucket.get();
    }
    private static Entry entry(String id) {
        Entry entry = ENTRIES.get(id);
        if (entry == null) throw new IllegalArgumentException("Unknown sauce: " + id);
        return entry;
    }
    public static String id(Fluid fluid) {
        for (var entry : ENTRIES.entrySet()) if (entry.getValue().source.get().isSame(fluid)) return entry.getKey();
        return null;
    }
    public static FluidStack mixed(SauceComposition composition, int amount) {
        if (amount <= 0 || amount > 1000) throw new IllegalArgumentException("Mixture volume");
        FluidStack result = new FluidStack(fluid(MIXED), amount);
        result.getOrCreateTag().put("composition", composition.save());
        return result;
    }
    /** A generic mixture without its complete canonical payload is never an admissible sauce. */
    public static java.util.Optional<SauceComposition> composition(FluidStack stack) {
        if (stack.isEmpty() || stack.getFluid() != fluid(MIXED) || !stack.hasTag()
                || !stack.getTag().contains("composition", net.minecraft.nbt.Tag.TAG_COMPOUND)) return java.util.Optional.empty();
        return SauceComposition.read(stack.getTag().getCompound("composition"));
    }
    public static boolean valid(FluidStack stack) {
        String id = id(stack.getFluid());
        // isSame() also matches flowing variants; a bottle/consumer requires the
        // registered source so it can preserve exactly the stack it accepted.
        if (id == null || stack.getFluid() != fluid(id)) return false;
        if (!id.equals(MIXED)) return !stack.hasTag(); // legacy named sauce only
        return stack.hasTag() && stack.getTag().getAllKeys().equals(java.util.Set.of("composition"))
                && composition(stack).isPresent();
    }
    public static ResourceLocation texture(String id, boolean flowing) {
        // Generic carrier has no world bucket; reuse an existing sauce visual, not a new asset.
        return new ResourceLocation(MOD, "block/" + (id.equals(MIXED) ? "chilli_sauce" : id)
                + (flowing ? "_flow" : "_still"));
    }
}
