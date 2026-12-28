package com.goodcontent.spicesandseasoning.seasoning;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="spices_and_seasoning",value=Dist.CLIENT)
public final class CakePredictionClient {
    private CakePredictionClient() {}

    static void replace(CakePrediction.Packet packet) { CakePrediction.acceptClient(Minecraft.getInstance().level,packet); }

    @SubscribeEvent public static void unload(net.minecraftforge.event.level.ChunkEvent.Unload event) {
        if (event.getLevel() instanceof net.minecraft.client.multiplayer.ClientLevel level)
            CakePrediction.unwatchClient(level,event.getChunk().getPos().toLong());
    }
    @SubscribeEvent public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        CakePrediction.ownClient(null);
    }
}
