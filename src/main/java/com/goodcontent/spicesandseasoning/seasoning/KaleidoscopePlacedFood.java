package com.goodcontent.spicesandseasoning.seasoning;

import com.goodcontent.spicesandseasoning.api.SpiceApi;
import com.goodcontent.spicesandseasoning.api.event.NativePlacedServingEvent;
import com.goodcontent.spicesandseasoning.api.event.NativePlacedAgeEvent;
import com.goodcontent.spicesandseasoning.runtime.SpiceRuntime;
import com.github.ysbbbbbb.kaleidoscopecookery.block.food.FoodBiteBlock;
import com.github.ysbbbbbb.kaleidoscopecookery.block.food.FoodBiteOneByTwoBlock;
import com.github.ysbbbbbb.kaleidoscopecookery.block.food.FoodBiteThreeByThreeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Objects;
import java.util.function.Supplier;

/** Optional pinned-KC placed-food bridge. Native eat remains the ONLY hunger/effect/quality
 * action; this observes its exact FoodData arguments and successful block debit. */
public final class KaleidoscopePlacedFood {
    private record NativeHunger(int nutrition, float saturation) {}
    private record Anchor(BlockPos pos, BlockState state) {}
    private static final class Bite {
        NativeHunger hunger;
    }
    private static final ThreadLocal<Bite> CURRENT = new ThreadLocal<>();
    private static boolean registered;
    private KaleidoscopePlacedFood() {}

    public static synchronized void register() {
        if (registered) throw new IllegalStateException("KC placed serving registered twice");
        int matched = 0;
        for (var entry : ForgeRegistries.ITEMS.getEntries()) {
            if (entry.getValue() instanceof BlockItem block && block.getBlock() instanceof FoodBiteBlock food) {
                int maximum = food.getMaxBites();
                if (maximum < 1 || maximum > 64) throw new IllegalStateException("Invalid KC bite count");
                SpiceApi.registerServingAdapter(entry.getKey().location(), stack -> maximum);
                matched++;
            }
        }
        if (matched == 0) throw new IllegalStateException("KC item registry has no placed servings");
        PlacedFoodAdapters.register(new PlacedFoodAdapters.Adapter() {
            @Override public boolean supports(BlockState state) { return state.getBlock() instanceof FoodBiteBlock; }
            @Override public int remaining(BlockState state) { return KaleidoscopePlacedFood.remaining(state); }
        });
        registered = true;
    }

    public static int remaining(BlockState state) {
        if (!(state.getBlock() instanceof FoodBiteBlock food)) return 0;
        int maximum = food.getMaxBites(), bites = state.getValue(food.getBites());
        if (maximum < 1 || maximum > 64 || bites < 0 || bites > maximum)
            throw new IllegalStateException("Invalid native KC bite count");
        return maximum - bites;
    }

    /** KC 1x2 LEFT resolves to RIGHT one counterclockwise step; 3x3 PART offsets
     * are absolute world X/Z rather than facing-relative. */
    public static BlockPos anchor(BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof FoodBiteOneByTwoBlock
                && state.getValue(FoodBiteOneByTwoBlock.POSITION) == FoodBiteOneByTwoBlock.LEFT)
            return pos.relative(state.getValue(FoodBiteBlock.FACING).getCounterClockWise());
        if (state.getBlock() instanceof FoodBiteThreeByThreeBlock) {
            var part = state.getValue(FoodBiteThreeByThreeBlock.PART);
            return pos.offset(-part.getPosX(), 0, -part.getPosY());
        }
        return pos;
    }

    private static Anchor installedAnchor(ServerLevel level, BlockPos clicked, BlockState state) {
        BlockPos pos = anchor(clicked, state);
        if (!level.hasChunkAt(pos)) return null;
        BlockState anchor = level.getBlockState(pos);
        if (anchor.getBlock() != state.getBlock()) return null;
        if (state.getBlock() instanceof FoodBiteOneByTwoBlock &&
                (anchor.getValue(FoodBiteOneByTwoBlock.POSITION) != FoodBiteOneByTwoBlock.RIGHT
                        || anchor.getValue(FoodBiteBlock.FACING) != state.getValue(FoodBiteBlock.FACING))) return null;
        if (state.getBlock() instanceof FoodBiteThreeByThreeBlock &&
                (!anchor.getValue(FoodBiteThreeByThreeBlock.PART).isCenter()
                        || anchor.getValue(FoodBiteBlock.FACING) != state.getValue(FoodBiteBlock.FACING))) return null;
        return new Anchor(pos, anchor);
    }

    /** Called only by the native FoodBiteBlock.eat FoodData.eat(IF) callsite, without
     * changing its arguments or adding an extra quality multiplier. */
    public static void observeHunger(FoodData food, int nutrition, float saturation) {
        Bite current = CURRENT.get();
        if (current != null) {
            if (current.hunger != null) throw new IllegalStateException("KC native bite applied hunger twice");
            current.hunger = new NativeHunger(nutrition, saturation);
        }
        food.eat(nutrition, saturation);
    }

    /** Scope starts at the actual native eat invocation, not use/preview. A cleanup click
     * at max bites never calls eat, and no failed/cancelled action can post an award. */
    public static InteractionResult eat(FoodBiteBlock food, Level level, BlockPos clicked,
                                        BlockState state, Player actor, Supplier<InteractionResult> nativeEat) {
        Objects.requireNonNull(nativeEat);
        if (!registered || !(level instanceof ServerLevel server)) return nativeEat.get();
        Anchor installed = installedAnchor(server, clicked, state);
        if (installed == null || installed.state().getBlock() != food) return InteractionResult.FAIL;
        BlockPos origin = installed.pos();
        BlockState before = installed.state();
        int maximum = food.getMaxBites(), count = remaining(before);
        if (count == 0) return nativeEat.get();
        ItemStack serving = new ItemStack(food.asItem());
        if (serving.isEmpty()) throw new IllegalStateException("KC native placed food has no item");
        int quality = before.getValue(FoodBiteBlock.QUALITY);
        if (quality != FoodBiteBlock.DEFAULT_QUALITY)
            serving.getOrCreateTag().putInt("kaleidoscope_cookery:quality", quality);
        serving = PlacedFoodAdapters.preview(server, origin, before, serving);
        Bite prior = CURRENT.get(), operation = new Bite();
        CURRENT.set(operation);
        try {
            ItemStack portion = serving;
            double fraction = NativeBiteTransition.fraction(maximum);
            return ServingContext.call(portion, fraction, () -> {
                InteractionResult result = nativeEat.get();
                if (!result.consumesAction()) return result;
                BlockState after = server.getBlockState(origin);
                int next = after.getBlock() == before.getBlock() ? remaining(after) : 0;
                if (!NativeBiteTransition.debited(true, maximum, count, next,
                        after.getBlock() == before.getBlock())) return result;
                if (operation.hunger == null) throw new IllegalStateException("KC bite debited without native hunger argument");
                // Heat may carry the paid original's age before the immutable nutrition
                // snapshot. This event is posted only after the native block debit.
                MinecraftForge.EVENT_BUS.post(new NativePlacedAgeEvent(server, origin, portion, count));
                // This advances only Spice's placed seasoning ledger. The event carries the
                // captured NEXT portion and the actual native hunger/saturation numbers.
                PlacedFoodAdapters.completed(server, origin, before);
                if (actor instanceof ServerPlayer player && !(player instanceof FakePlayer)
                        && player.connection != null && !player.hasDisconnected()) {
                    double units = com.goodcontent.spicesandseasoning.core.SpiceMath.boundedPaidUnits(
                            SpiceApi.resolveUnits(player, portion)); // exact per-bite dose within the paid SPI
                    MinecraftForge.EVENT_BUS.post(new NativePlacedServingEvent(player, portion,
                            operation.hunger.nutrition(), operation.hunger.saturation(), fraction, units));
                    SpiceRuntime.applyCompletedUnits(player, units); // HP once, NOT a second Diet award.
                }
                return result;
            });
        } finally {
            if (prior == null) CURRENT.remove(); else CURRENT.set(prior);
        }
    }

    /** The KC 1x2 override omits super.setPlacedBy; other families already reach
     * Spice's Block.setPlacedBy hook. */
    public static void placedOneByTwo(Level level, BlockPos pos, BlockState state, ItemStack original) {
        if (registered && level instanceof ServerLevel server && state.getBlock() instanceof FoodBiteOneByTwoBlock) {
            Anchor installed = installedAnchor(server, pos, state);
            if (installed != null) PlacedFoodAdapters.placed(server, installed.pos(), installed.state(), original);
        }
    }
}
