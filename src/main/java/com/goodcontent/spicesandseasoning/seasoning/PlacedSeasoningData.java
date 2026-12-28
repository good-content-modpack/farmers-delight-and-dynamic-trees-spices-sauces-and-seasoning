package com.goodcontent.spicesandseasoning.seasoning;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.registries.ForgeRegistries;

/** Dimension-local persisted portion ledger; contains no item/food copies. */
public final class PlacedSeasoningData extends SavedData {
    private record Entry(String block, PortionLedger ledger) {}
    private final Map<Long,Map<Long,Entry>> chunks = new HashMap<>();
    private final CompoundTag opaque;

    public PlacedSeasoningData() { this(null); }
    private PlacedSeasoningData(CompoundTag opaque) { this.opaque = opaque; }

    public static PlacedSeasoningData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(PlacedSeasoningData::load, PlacedSeasoningData::new, "spices_and_seasoning_servings");
    }
    private static String id(BlockState state) {
        if (PlacedFoodAdapters.vanillaCandleCake(state)) return "minecraft:cake";
        return Objects.requireNonNull(ForgeRegistries.BLOCKS.getKey(state.getBlock())).toString();
    }
    public Optional<PortionLedger> find(BlockPos pos, BlockState state, int remaining) {
        Entry entry = chunks.getOrDefault(chunkKey(pos),Map.of()).get(pos.asLong());
        return entry != null && entry.block.equals(id(state)) && entry.ledger.remaining() == remaining
                ? Optional.of(entry.ledger) : Optional.empty();
    }
    public void put(BlockPos pos, BlockState state, PortionLedger ledger) {
        if (opaque != null) return;
        if (ledger.dose().totalMb() == 0) { clear(pos); return; }
        SeasoningNbt.requirePersistable(ledger.dose());
        putEntry(pos,new Entry(id(state),ledger)); setDirty();
    }
    private static long chunkKey(BlockPos pos) { return ChunkPos.asLong(pos.getX() >> 4,pos.getZ() >> 4); }
    private Entry putEntry(BlockPos pos,Entry entry) {
        return chunks.computeIfAbsent(chunkKey(pos),ignored -> new HashMap<>()).put(pos.asLong(),entry);
    }
    public void clear(BlockPos pos) {
        if (opaque != null) return;
        long key = chunkKey(pos);
        var bucket = chunks.get(key);
        if (bucket == null || bucket.remove(pos.asLong()) == null) return;
        if (bucket.isEmpty()) chunks.remove(key);
        setDirty();
    }
    Set<Long> chunkKeys() { return Set.copyOf(chunks.keySet()); }
    Set<Long> cakesIn(long key) {
        var bucket = chunks.get(key);
        if (bucket == null) return Set.of();
        var result = new java.util.HashSet<Long>();
        bucket.forEach((pos,entry) -> { if (entry.block.equals("minecraft:cake")) result.add(pos); });
        return result;
    }
    public void consume(BlockPos pos, BlockState before, int remaining) {
        if (opaque != null) return;
        find(pos, before, remaining).ifPresent(ledger -> {
            Optional<PortionLedger> next = ledger.consume();
            if (next.isEmpty()) clear(pos);
            else { putEntry(pos,new Entry(id(before),next.get())); setDirty(); }
        });
    }
    @Override public CompoundTag save(CompoundTag tag) {
        if (opaque != null) return opaque.copy();
        tag.putInt("v", 1); ListTag list = new ListTag();
        chunks.values().stream().flatMap(bucket -> bucket.entrySet().stream()).sorted(Map.Entry.comparingByKey()).forEach(e -> {
            CompoundTag row = new CompoundTag(); row.putLong("pos", e.getKey()); row.putString("block", e.getValue().block);
            row.putInt("remaining", e.getValue().ledger.remaining()); row.put("dose", SeasoningNbt.encode(e.getValue().ledger.dose())); list.add(row);
        }); tag.put("entries", list); return tag;
    }
    public static PlacedSeasoningData load(CompoundTag tag) {
        if (!tag.getAllKeys().equals(Set.of("v", "entries")) || !tag.contains("v", Tag.TAG_INT) || tag.getInt("v") != 1
                || !(tag.get("entries") instanceof ListTag list)
                || (list.getElementType() != Tag.TAG_COMPOUND && !(list.isEmpty() && list.getElementType() == Tag.TAG_END)))
            return readOnly(tag);
        PlacedSeasoningData data = new PlacedSeasoningData();
        for (Tag value : list) {
            if (!(value instanceof CompoundTag row) || !row.getAllKeys().equals(Set.of("pos", "remaining", "block", "dose"))
                    || !row.contains("pos", Tag.TAG_LONG) || !row.contains("remaining", Tag.TAG_INT)
                    || !row.contains("block", Tag.TAG_STRING) || !row.contains("dose", Tag.TAG_COMPOUND)) return readOnly(tag);
            String rawId = row.getString("block");
            var block = ResourceLocation.tryParse(rawId);
            var dose = SeasoningNbt.decode(row.getCompound("dose"));
            long pos = row.getLong("pos");
            if (block == null || !block.toString().equals(rawId) || dose.isEmpty() || dose.get().totalMb() == 0) return readOnly(tag);
            try {
                if (data.putEntry(BlockPos.of(pos),new Entry(rawId,new PortionLedger(row.getInt("remaining"),dose.get()))) != null)
                    return readOnly(tag);
            }
            catch (IllegalArgumentException invalid) { return readOnly(tag); }
        }
        return data;
    }
    private static PlacedSeasoningData readOnly(CompoundTag raw) {
        LogUtils.getLogger().warn("Unsupported or malformed placed seasoning ledger; preserving its data and disabling writes");
        return new PlacedSeasoningData(raw.copy());
    }
}
