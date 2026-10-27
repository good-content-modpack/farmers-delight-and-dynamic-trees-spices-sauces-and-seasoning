package com.bettercontent.betterspicyfarmers.seasoning;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CakeBlock;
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
    public static int remaining(BlockState state) {
        for(Adapter a:ADAPTERS) if(a.supports(state)) return Math.max(0,a.remaining(state));
        return 0;
    }
    public static boolean isSupportedItem(ItemStack stack) {
        return com.bettercontent.betterspicyfarmers.api.SpiceApi.hasServingAdapter(stack) ||
                stack.getItem() instanceof BlockItem b && remaining(b.getBlock().defaultBlockState())>0;
    }
    public static void placed(Level level,BlockPos pos,BlockState state,ItemStack item) {
        if(!(level instanceof ServerLevel server)) return;
        var data=PlacedSeasoningData.get(server); data.clear(pos);
        int count=remaining(state);
        if(count>0) SeasoningNbt.read(item).filter(d -> d.totalMb()>0).ifPresent(d -> data.put(pos,state,new PortionLedger(count,d)));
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
    public static void replaced(Level level,BlockPos pos,BlockState before,BlockState after) {
        if(before.getBlock()!=after.getBlock() && level instanceof ServerLevel server)
            PlacedSeasoningData.get(server).clear(pos);
    }
}
