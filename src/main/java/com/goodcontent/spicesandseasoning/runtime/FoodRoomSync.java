package com.goodcontent.spicesandseasoning.runtime;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Vanilla does not normally send positive-to-positive saturation changes. */
public final class FoodRoomSync {
    private static final Map<ServerPlayer,Boolean> ROOM = new WeakHashMap<>();
    private FoodRoomSync() {}

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) sendIfChanged(player);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sendIfChanged(player);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        ROOM.remove(event.getEntity());
    }
    @SubscribeEvent public static void stop(net.minecraftforge.event.server.ServerStoppedEvent event) { ROOM.clear(); }

    private static void sendIfChanged(ServerPlayer player) {
        if (player.connection == null || player.hasDisconnected() || player instanceof net.minecraftforge.common.util.FakePlayer) return;
        var food = player.getFoodData();
        boolean room = com.goodcontent.spicesandseasoning.core.SpiceMath.saturationRoom(food.getFoodLevel(),food.getSaturationLevel());
        var previous = ROOM.put(player,room);
        if (previous == null || previous != room) {
            // Use the existing vanilla prediction state, sending only on eligibility transitions.
            player.connection.send(new ClientboundSetHealthPacket(player.getHealth(),food.getFoodLevel(),food.getSaturationLevel()));
        }
    }
}
