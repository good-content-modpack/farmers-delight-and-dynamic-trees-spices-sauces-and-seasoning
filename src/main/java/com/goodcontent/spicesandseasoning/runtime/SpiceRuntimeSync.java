package com.goodcontent.spicesandseasoning.runtime;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.server.ServerLifecycleHooks;
import java.util.Optional;
import java.util.function.Supplier;

/** Forge already sends SERVER config at login. This also carries validated live-reload values to guides. */
final class SpiceRuntimeSync {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("spices_and_seasoning", "runtime_config"), () -> VERSION,
            VERSION::equals, VERSION::equals);
    private SpiceRuntimeSync() {}
    static void register(IEventBus bus) {
        CHANNEL.registerMessage(0, Settings.class, Settings::encode, Settings::decode, Settings::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        bus.addListener(SpiceRuntimeSync::reload);
        bus.addListener(SpiceRuntimeSync::unload);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(SpiceRuntimeSync::login);
    }
    private static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player)
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), SpiceRuntimeConfig.localSettings());
    }
    private static void reload(ModConfigEvent.Reloading event) {
        if (!SpiceRuntimeConfig.owns(event.getConfig())) return;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) server.execute(() -> CHANNEL.send(PacketDistributor.ALL.noArg(), SpiceRuntimeConfig.localSettings()));
    }
    private static void unload(ModConfigEvent.Unloading event) {
        if (SpiceRuntimeConfig.owns(event.getConfig())) SpiceRuntimeConfig.clearRemote();
    }
    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "spices_and_seasoning", value = net.minecraftforge.api.distmarker.Dist.CLIENT)
    public static final class ClientLogout {
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
            SpiceRuntimeConfig.clearRemote(event.getConnection());
        }
    }

    record Settings(double hpPerUnit, double hpCap, double miningCap, double movementCap) {
        Settings {
            bounded(hpPerUnit, 8); bounded(hpCap, 8); bounded(miningCap, .4); bounded(movementCap, .2);
        }
        private static void bounded(double value, double max) {
            if (!Double.isFinite(value) || value < 0 || value > max) throw new IllegalArgumentException("Invalid runtime setting");
        }
        static void encode(Settings value, FriendlyByteBuf out) {
            out.writeDouble(value.hpPerUnit); out.writeDouble(value.hpCap);
            out.writeDouble(value.miningCap); out.writeDouble(value.movementCap);
        }
        static Settings decode(FriendlyByteBuf in) {
            return new Settings(in.readDouble(), in.readDouble(), in.readDouble(), in.readDouble());
        }
        static void handle(Settings settings, Supplier<NetworkEvent.Context> contexts) {
            var context = contexts.get();
            context.enqueueWork(() -> SpiceRuntimeConfig.acceptRemote(context.getNetworkManager(), settings));
            context.setPacketHandled(true);
        }
    }
}
