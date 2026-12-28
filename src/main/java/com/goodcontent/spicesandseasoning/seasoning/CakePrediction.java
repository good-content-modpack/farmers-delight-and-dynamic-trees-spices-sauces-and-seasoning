package com.goodcontent.spicesandseasoning.seasoning;

import com.goodcontent.spicesandseasoning.api.SpiceCatalog;
import com.goodcontent.spicesandseasoning.api.SpiceProfilesReloadedEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;

/** Watchers get only the positive next-bite predicate and portion/state discriminator. */
public final class CakePrediction {
    private static final int LIMIT = 512;
    private static final String VERSION = "1";
    private static final net.minecraftforge.network.simple.SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SpiceCatalog.MOD_ID,"cake_prediction"), () -> VERSION, VERSION::equals, VERSION::equals);
    private static final Map<Long,Map<Long,Integer>> CLIENT_CHUNKS = new java.util.HashMap<>();
    private static Level clientOwner;
    private CakePrediction() {}

    static void acceptClient(Level level,Packet packet) {
        if (level == null || !level.isClientSide || !level.dimension().location().equals(packet.dimension())) return;
        ownClient(level);
        if (packet.reset()) CLIENT_CHUNKS.remove(packet.chunk());
        for (var row : packet.rows().entrySet()) {
            if (row.getValue() == 0) {
                var chunk = CLIENT_CHUNKS.get(packet.chunk());
                if (chunk != null) {
                    chunk.remove(row.getKey());
                    if (chunk.isEmpty()) CLIENT_CHUNKS.remove(packet.chunk());
                }
            } else CLIENT_CHUNKS.computeIfAbsent(packet.chunk(),ignored -> new java.util.HashMap<>()).put(row.getKey(),row.getValue());
        }
    }

    public static boolean clientNextIsSpicy(Level level,BlockPos pos,BlockState state) {
        if (!level.isClientSide || !cake(state)) return false;
        ownClient(level);
        Integer portions = CLIENT_CHUNKS.getOrDefault(new ChunkPos(pos).toLong(),Map.of()).get(pos.asLong());
        return portions != null && portions == PlacedFoodAdapters.remaining(state);
    }
    static void unwatchClient(Object level,long chunk) { if (clientOwner != null && clientOwner == level) CLIENT_CHUNKS.remove(chunk); }
    static void ownClient(Level level) {
        if (clientOwner != level) { CLIENT_CHUNKS.clear(); clientOwner = level; }
    }

    static void register() {
        CHANNEL.messageBuilder(Packet.class,0,NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Packet::encode).decoder(Packet::decode)
                .consumerMainThread((packet,context) -> {
                    if (context.get().getNetworkManager().isConnected())
                        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                                () -> () -> CakePredictionClient.replace(packet));
                }).add();
        MinecraftForge.EVENT_BUS.addListener(CakePrediction::watch);
        MinecraftForge.EVENT_BUS.addListener(CakePrediction::unwatch);
        MinecraftForge.EVENT_BUS.addListener(CakePrediction::profiles);
    }

    private static void watch(ChunkWatchEvent.Watch event) {
        var level = event.getLevel();
        var data = PlacedSeasoningData.get(level);
        snapshot(level,event.getChunk(),data,packet -> CHANNEL.send(PacketDistributor.PLAYER.with(event::getPlayer),packet));
    }

    private static void unwatch(ChunkWatchEvent.UnWatch event) {
        var player = event.getPlayer();
        if (player.connection != null && !player.hasDisconnected())
            CHANNEL.send(PacketDistributor.PLAYER.with(event::getPlayer),
                    new Packet(event.getLevel().dimension().location(),event.getPos().toLong(),true,Map.of()));
    }

    private static void profiles(SpiceProfilesReloadedEvent event) {
        var server = event.server();
        if (server == null) return;
        for (ServerLevel level : server.getAllLevels()) {
            var data = PlacedSeasoningData.get(level);
            for (long key : data.chunkKeys()) {
                var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key));
                if (chunk != null) snapshot(level,chunk,data,packet -> CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk),packet));
            }
        }
    }

    static boolean cake(BlockState state) { return state.is(Blocks.CAKE) || PlacedFoodAdapters.vanillaCandleCake(state); }

    private static int positiveNext(PlacedSeasoningData data, BlockPos pos, BlockState state) {
        if (!cake(state)) return 0;
        int remaining = PlacedFoodAdapters.remaining(state);
        return data.find(pos,state,remaining).filter(ledger -> ledger.next().units(id -> SpiceCatalog.sauce(id).unitsPerMb()) > 0)
                .map(ledger -> remaining).orElse(0);
    }

    static void update(ServerLevel level,BlockPos pos,PlacedSeasoningData data) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4,pos.getZ() >> 4);
        if (chunk == null) return;
        int remaining = positiveNext(data,pos,chunk.getBlockState(pos));
        var packet = new Packet(level.dimension().location(),chunk.getPos().toLong(),false,Map.of(pos.asLong(),remaining));
        CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk),packet);
    }

    private static void snapshot(ServerLevel level,LevelChunk chunk,PlacedSeasoningData data,Consumer<Packet> send) {
        ResourceLocation dimension = level.dimension().location();
        long key = chunk.getPos().toLong();
        boolean reset = true;
        var rows = new LinkedHashMap<Long,Integer>();
        for (long packed : data.cakesIn(key)) {
            BlockPos pos = BlockPos.of(packed);
            int remaining = positiveNext(data,pos,chunk.getBlockState(pos));
            if (remaining == 0) continue;
            rows.put(packed,remaining);
            if (rows.size() == LIMIT) {
                send.accept(new Packet(dimension,key,reset,rows));
                reset=false;
                rows.clear();
            }
        }
        if (reset || !rows.isEmpty()) send.accept(new Packet(dimension,key,reset,rows));
    }

    record Packet(ResourceLocation dimension,long chunk,boolean reset,Map<Long,Integer> rows) {
        Packet {
            if (rows.size() > LIMIT) throw new IllegalArgumentException("Too many cake predictions");
            rows.forEach((packed,remaining) -> {
                if (!new ChunkPos(BlockPos.of(packed)).equals(new ChunkPos(chunk)) || remaining < 0 || remaining > 7)
                    throw new IllegalArgumentException("Invalid cake prediction identity");
            });
            rows=Map.copyOf(rows);
        }
        void encode(FriendlyByteBuf output) {
            output.writeResourceLocation(dimension);
            output.writeLong(chunk);
            output.writeBoolean(reset);
            output.writeVarInt(rows.size());
            rows.forEach((pos,left) -> output.writeLong(pos).writeByte(left));
        }
        static Packet decode(FriendlyByteBuf input) {
            var dimension=input.readResourceLocation();
            long chunk=input.readLong();
            boolean reset=input.readBoolean();
            int count=input.readVarInt();
            if (count < 0 || count > LIMIT) throw new IllegalArgumentException("Invalid cake prediction count");
            var values=new LinkedHashMap<Long,Integer>();
            for (int i=0;i<count;i++) if (values.put(input.readLong(),(int)input.readUnsignedByte()) != null)
                throw new IllegalArgumentException("Duplicate cake prediction");
            return new Packet(dimension,chunk,reset,values);
        }
    }
}
