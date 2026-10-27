package com.bettercontent.betterspicyfarmers.data;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.api.SpiceProfilesReloadedEvent;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import org.slf4j.Logger;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/** Root potencies and explicit ingredient equivalents publish together, then synchronize. */
public final class SpiceData {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SpiceCatalog.MOD_ID, "profiles"), () -> "1", "1"::equals, "1"::equals);
    private static boolean registered;
    private SpiceData() {}
    public static synchronized void register() {
        if (registered) throw new IllegalStateException("Spice data registered twice");
        registered = true;
        CHANNEL.messageBuilder(ProfilePacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ProfilePacket::encode).decoder(ProfilePacket::decode)
                .consumerMainThread(ProfilePacket::handle).add();
        MinecraftForge.EVENT_BUS.addListener(SpiceData::addReloadListener);
        MinecraftForge.EVENT_BUS.addListener(SpiceData::sync);
    }
    private static void addReloadListener(AddReloadListenerEvent event) { event.addListener(new Reload()); }
    private static void sync(OnDatapackSyncEvent event) {
        ProfilePacket packet = new ProfilePacket(SpiceCatalog.roots(), SpiceCatalog.preparations());
        if (event.getPlayer() == null) CHANNEL.send(PacketDistributor.ALL.noArg(), packet);
        else CHANNEL.send(PacketDistributor.PLAYER.with(event::getPlayer), packet);
    }
    private static final class Reload extends SimpleJsonResourceReloadListener {
        private Reload() { super(new Gson(), "spice_potencies"); }
        @Override protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager, ProfilerFiller profiler) {
            LinkedHashMap<String, Double> roots = new LinkedHashMap<>();
            LinkedHashMap<String, SpiceCatalog.IngredientEquivalent> forms = new LinkedHashMap<>();
            // Resource priority first resolves each identity; distinct identities then have deterministic order.
            for (var entry : new TreeMap<>(resources).entrySet()) {
                var document = SpiceProfileCodec.parse(entry.getValue());
                roots.putAll(document.roots());
                forms.putAll(document.preparations());
            }
            SpiceCatalog.configureProfiles(roots, forms);
            MinecraftForge.EVENT_BUS.post(new SpiceProfilesReloadedEvent());
            LOGGER.info("Loaded {} validated Spice roots and {} ingredient profiles", SpiceCatalog.roots().size(), SpiceCatalog.preparations().size());
        }
    }
    private record ProfilePacket(Map<String, Double> roots, Map<String, SpiceCatalog.IngredientEquivalent> preparations) {
        private ProfilePacket { roots = Map.copyOf(roots); preparations = Map.copyOf(preparations); }
        private void encode(FriendlyByteBuf buffer) {
            buffer.writeVarInt(SpiceCatalog.VERSION);
            buffer.writeVarInt(roots.size());
            new TreeMap<>(roots).forEach((key, value) -> { buffer.writeUtf(key, 80); buffer.writeDouble(value); });
            buffer.writeVarInt(preparations.size());
            new TreeMap<>(preparations).forEach((key, value) -> {
                buffer.writeUtf(key, 160); buffer.writeUtf(value.rootId(), 80); buffer.writeDouble(value.rootEquivalents());
            });
        }
        private static ProfilePacket decode(FriendlyByteBuf buffer) {
            if (buffer.readVarInt() != SpiceCatalog.VERSION) throw new IllegalArgumentException("Unknown Spice packet schema");
            int size = buffer.readVarInt();
            if (size != SpiceCatalog.defaultRoots().size()) throw new IllegalArgumentException("Invalid Spice packet size");
            LinkedHashMap<String, Double> roots = new LinkedHashMap<>();
            for (int i = 0; i < size; i++) {
                String key = buffer.readUtf(80);
                double value = buffer.readDouble();
                if (!SpiceCatalog.defaultRoots().containsKey(key) || !Double.isFinite(value) || value < 0 || value > 1_000
                        || roots.put(key, value) != null) throw new IllegalArgumentException("Invalid Spice root packet");
            }
            int count = buffer.readVarInt();
            if (count < 0 || count > 256) throw new IllegalArgumentException("Invalid Spice preparation packet size");
            LinkedHashMap<String, SpiceCatalog.IngredientEquivalent> forms = new LinkedHashMap<>();
            for (int i = 0; i < count; i++) {
                String key = buffer.readUtf(160);
                var profile = new SpiceCatalog.IngredientEquivalent(buffer.readUtf(80), buffer.readDouble());
                if (forms.put(key, profile) != null) throw new IllegalArgumentException("Duplicate Spice preparation packet entry");
            }
            SpiceCatalog.validatePreparations(forms);
            return new ProfilePacket(roots, forms);
        }
        private static void handle(ProfilePacket packet, Supplier<NetworkEvent.Context> context) {
            SpiceCatalog.configureProfiles(packet.roots, packet.preparations);
            MinecraftForge.EVENT_BUS.post(new SpiceProfilesReloadedEvent());
            context.get().setPacketHandled(true);
        }
    }
}
