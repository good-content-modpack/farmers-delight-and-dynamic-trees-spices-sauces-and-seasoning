package com.bettercontent.betterspicyfarmers.tree;

import net.minecraft.network.chat.Component;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Ordinary requirements information only; never a warning or risk confirmation prompt. */
public final class TreeInformation {
    private TreeInformation() {}
    public static void tooltip(ItemTooltipEvent event) {
        var id = ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem());
        if (id == null || !id.getNamespace().equals(TreeContent.MOD_ID)) return;
        if (id.getPath().equals("cinnamon_seed") || id.getPath().equals("clove_seed")) {
            event.getToolTip().add(Component.translatable("tooltip.better_spicy_farmers.tree.requirements"));
            event.getToolTip().add(Component.translatable("tooltip.better_spicy_farmers.tree." + (id.getPath().startsWith("cinnamon") ? "cinnamon" : "clove")));
        }
    }
}
