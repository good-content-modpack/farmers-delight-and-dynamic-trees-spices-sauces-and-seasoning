package com.goodcontent.spicesandseasoning.client;

import com.goodcontent.spicesandseasoning.sauce.SauceBottleItem;
import com.goodcontent.spicesandseasoning.sauce.SauceContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SauceContent.MOD, value = Dist.CLIENT)
public final class SauceBottleTooltips {
    private SauceBottleTooltips() {}

    @SubscribeEvent
    public static void appendShiftDetails(ItemTooltipEvent event) {
        if (!Minecraft.getInstance().isSameThread() || !Screen.hasShiftDown()) return;
        SauceBottleItem.read(event.getItemStack()).ifPresent(value -> value.composition().roots().forEach((id, root) ->
                event.getToolTip().add(Component.translatable("item.spices_and_seasoning." + id)
                        .append(Component.literal(": " + root.equivalentPerMb().n() * 50 + "/" + root.equivalentPerMb().d()
                                + " equivalents/splash; potency " + root.potencyAtProduction().n() + "/" + root.potencyAtProduction().d())))));
    }
}
