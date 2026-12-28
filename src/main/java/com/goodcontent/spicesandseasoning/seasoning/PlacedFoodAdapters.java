package com.goodcontent.spicesandseasoning.seasoning;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import vectorwing.farmersdelight.common.block.*;
import java.util.*;

/** Bounded native families: vanilla cake, FD FeastBlock and FD PieBlock (including inherited subclasses).
 * Other placed-food implementations must register an explicit adapter; item-name matching is forbidden.
 */
public final class PlacedFoodAdapters {
    public interface Adapter {
        boolean supports(BlockState state);
        int remaining(BlockState state);
    }
    private static final List<Adapter> ADAPTERS=new ArrayList<>();
    static {
        register(new Adapter() {
            public boolean supports(BlockState s) { return s.getBlock() instanceof FeastBlock; }
            public int remaining(BlockState s) { return s.getValue(((FeastBlock)s.getBlock()).getServingsProperty()); }
        });
        register(new Adapter() {
            public boolean supports(BlockState s) { return s.getBlock() instanceof PieBlock; }
            public int remaining(BlockState s) { return ((PieBlock)s.getBlock()).getMaxBites()-s.getValue(PieBlock.BITES); }
        });
        register(new Adapter() {
            public boolean supports(BlockState s) { return s.getBlock().getClass()==CakeBlock.class; }
            public int remaining(BlockState s) { return 7-s.getValue(CakeBlock.BITES); }
        });
    }
    private PlacedFoodAdapters() {}
    public static synchronized void register(Adapter adapter) { ADAPTERS.add(Objects.requireNonNull(adapter)); }
    static boolean vanillaCandleCake(BlockState state) {
        return state.getBlock() instanceof CandleCakeBlock && state.is(BlockTags.CANDLE_CAKES)
                && "minecraft".equals(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock()).getNamespace());
    }
    public static int remaining(BlockState state) {
        if (vanillaCandleCake(state)) return 7;
        for (Adapter adapter : ADAPTERS) {
            if (adapter.supports(state)) return boundedRemaining(adapter.remaining(state));
        }
        return 0;
    }
    static int boundedRemaining(int reported) {
        return PortionLedger.supportsCount(reported) ? reported : 0;
    }
    public static boolean isSupportedItem(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem block) {
            // An item-yield declaration alone cannot override the block's ledger limit.
            return remaining(block.getBlock().defaultBlockState()) > 0;
        }
        return com.goodcontent.spicesandseasoning.api.SpiceApi.hasValidServingAdapter(stack);
    }
    public static void placed(Level level,BlockPos pos,BlockState state,ItemStack item) {
        if(!(level instanceof ServerLevel server)) return;
        var data=PlacedSeasoningData.get(server); data.clear(pos);
        int count=remaining(state);
        if(count>0) SeasoningNbt.read(item).filter(d -> d.totalMb()>0).ifPresent(d -> data.put(pos,state,new PortionLedger(count,d)));
        if (CakePrediction.cake(state)) CakePrediction.update(server,pos,data);
    }
    /** Preview never mutates the ledger; success hook alone commits exactly one portion. */
    public static ItemStack preview(Level level,BlockPos pos,BlockState state,ItemStack serving) {
        if(!(level instanceof ServerLevel server)) return serving;
        var ledger=PlacedSeasoningData.get(server).find(pos,state,remaining(state));
        if(ledger.isEmpty()) return serving;
        ItemStack result=serving.copy(); SeasoningNbt.write(result,ledger.get().next()); return result;
    }
    public static void completed(Level level,BlockPos pos,BlockState before) {
        if(level instanceof ServerLevel server) PlacedSeasoningData.get(server).consume(pos,before,remaining(before));
    }
    /** Native candle cake passes a synthetic unbitten CakeBlock state into eat; snapshot the real one. */
    public static boolean setCakeBite(LevelAccessor level, BlockPos pos, BlockState next, int flags) {
        if (!(level instanceof ServerLevel server)) return level.setBlock(pos,next,flags);
        BlockState before=server.getBlockState(pos);
        int count=remaining(before), afterCount=remaining(next);
        var data=PlacedSeasoningData.get(server);
        var paid=count>0 && afterCount==count-1 && (next.is(before.getBlock())
                || vanillaCandleCake(before) && next.is(Blocks.CAKE)) ? data.find(pos,before,count) : Optional.<PortionLedger>empty();
        boolean changed=level.setBlock(pos,next,flags);
        if (changed && level.getBlockState(pos)==next) {
            paid.ifPresent(ledger -> {
                // On the candle-to-bitten transition onRemove already cleared the old block's entry.
                var remaining=ledger.consume();
                if (remaining.isPresent()) data.put(pos,next,remaining.get()); else data.clear(pos);
            });
            CakePrediction.update(server,pos,data);
        }
        return changed;
    }
    public static void replaced(Level level,BlockPos pos,BlockState before,BlockState after) {
        if (before.getBlock()==after.getBlock() || !(level instanceof ServerLevel server)) return;
        if (before.is(Blocks.CAKE) && before.getValue(CakeBlock.BITES)==0 && vanillaCandleCake(after)
                || vanillaCandleCake(before) && after.is(Blocks.CAKE) && after.getValue(CakeBlock.BITES)==0) return;
        var data=PlacedSeasoningData.get(server);
        data.clear(pos);
        if (CakePrediction.cake(before)) CakePrediction.update(server,pos,data);
    }
}
