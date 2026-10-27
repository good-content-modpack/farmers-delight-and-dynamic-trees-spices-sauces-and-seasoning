package com.bettercontent.betterspicyfarmers.seasoning;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

/** Dimension-local persisted portion ledger; contains no item/food copies. */
public final class PlacedSeasoningData extends SavedData {
    private record Entry(String block,PortionLedger ledger) {}
    private final Map<Long,Entry> entries=new HashMap<>();
    public static PlacedSeasoningData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(PlacedSeasoningData::load,PlacedSeasoningData::new,"better_spicy_farmers_servings");
    }
    private static String id(BlockState state) { return Objects.requireNonNull(ForgeRegistries.BLOCKS.getKey(state.getBlock())).toString(); }
    public Optional<PortionLedger> find(BlockPos pos,BlockState state,int remaining) {
        Entry entry=entries.get(pos.asLong());
        if (entry==null) return Optional.empty();
        if (!entry.block.equals(id(state)) || entry.ledger.remaining()!=remaining) { clear(pos); return Optional.empty(); }
        return Optional.of(entry.ledger);
    }
    public void put(BlockPos pos,BlockState state,PortionLedger ledger) {
        if(ledger.dose().totalMb()==0) { clear(pos); return; }
        entries.put(pos.asLong(),new Entry(id(state),ledger)); setDirty();
    }
    public void clear(BlockPos pos) { if(entries.remove(pos.asLong())!=null) setDirty(); }
    public void consume(BlockPos pos,BlockState before,int remaining) {
        find(pos,before,remaining).ifPresent(ledger -> {
            Optional<PortionLedger> next=ledger.consume();
            if(next.isEmpty()) clear(pos); else { entries.put(pos.asLong(),new Entry(id(before),next.get())); setDirty(); }
        });
    }
    @Override public CompoundTag save(CompoundTag tag) {
        tag.putInt("v",1); ListTag list=new ListTag();
        entries.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            CompoundTag row=new CompoundTag(); row.putLong("pos",e.getKey()); row.putString("block",e.getValue().block);
            row.putInt("remaining",e.getValue().ledger.remaining()); row.put("dose",SeasoningNbt.encode(e.getValue().ledger.dose())); list.add(row);
        }); tag.put("entries",list); return tag;
    }
    public static PlacedSeasoningData load(CompoundTag tag) {
        PlacedSeasoningData data=new PlacedSeasoningData();
        if(tag.getInt("v")!=1) return data;
        ListTag list=tag.getList("entries",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++) {
            CompoundTag row=list.getCompound(i);
            if(!row.contains("pos",Tag.TAG_LONG) || !row.contains("remaining",Tag.TAG_INT) || !row.contains("block",Tag.TAG_STRING)) continue;
            SeasoningNbt.decode(row.getCompound("dose")).ifPresent(dose -> {
                try { data.entries.put(row.getLong("pos"),new Entry(row.getString("block"),new PortionLedger(row.getInt("remaining"),dose))); }
                catch(IllegalArgumentException ignored) { /* Reject invalid owned ledger; do not manufacture servings. */ }
            });
        } return data;
    }
}
