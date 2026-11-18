package com.bettercontent.betterspicyfarmers.client;

import com.bettercontent.betterspicyfarmers.sauce.create.SauceMachineMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.registries.ForgeRegistries;

/** Real in-game container: ghost ingredient buttons, saved setting and explicit waiting text. */
public final class SauceMachineScreen extends AbstractContainerScreen<SauceMachineMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("better_spicy_farmers", "textures/gui/kettle.png");
    public SauceMachineScreen(SauceMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title); imageWidth = 176; imageHeight = 166;
    }
    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 176, 166);
        int max = menu.machine().saucer() ? Math.max(1, menu.fourth())*20 : 1200;
        graphics.fill(leftPos+105, topPos+37, leftPos+105+Math.min(58, 58*menu.progress()/max), topPos+40, 0xffb45127);
        if (menu.machine().saucer()) {
            for (int i = 1; i <= 5; i++) {
                graphics.fill(leftPos+35+i*19, topPos+53, leftPos+51+i*19, topPos+70,
                        menu.second() == i ? 0xffb37535 : 0xff4c4140);
                graphics.drawString(font, Integer.toString(i), leftPos+41+i*19, topPos+58, 0xffffffff, false);
            }
        } else {
            var choices = menu.machine().selections();
            for (int i = 0; i < 6; i++) {
                int left = leftPos+39+i%3*18, top = topPos+55+i/3*13;
                graphics.fill(left, top, left+17, top+12, 0xff4c4140);
                if (i < choices.size()) {
                    var item = ForgeRegistries.ITEMS.getValue(choices.get(i).id());
                    if (item != null) graphics.renderItem(item.getDefaultInstance(), left+1, top-2);
                    graphics.drawString(font, Integer.toString(choices.get(i).count()), left+9, top+3, 0xffffffff, true);
                } else graphics.drawString(font, "+", left+6, top+2, 0xffffffff, false);
            }
        }
    }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xfff3dfb7, false);
        // Ghost selection occupies the vanilla inventory-label row. The 3x9
        // player grid is clear without a second dark label beneath the buttons.
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0) {
            int localX = (int)x-leftPos, localY = (int)y-topPos;
            if (menu.machine().saucer() && localY >= 53 && localY < 70) {
                for (int i = 1; i <= 5; i++) if (localX >= 35+i*19 && localX < 51+i*19) {
                    if (Minecraft.getInstance().gameMode != null) Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu.containerId, i);
                    return true;
                }
            }
            if (!menu.machine().saucer()) for (int i = 0; i < 6; i++) {
                int left = 39+i%3*18, top = 55+i/3*13;
                if (localX >= left && localX < left+17 && localY >= top && localY < top+12) {
                    if (Minecraft.getInstance().gameMode != null) Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu.containerId, 100+i);
                    return true;
                }
            }
        }
        return super.mouseClicked(x, y, button);
    }
    @Override public void render(GuiGraphics graphics, int x, int y, float partial) {
        renderBackground(graphics); super.render(graphics, x, y, partial); renderTooltip(graphics, x, y);
        graphics.fill(leftPos, topPos-15, leftPos+imageWidth, topPos-1, 0xee211d1b);
        graphics.drawString(font, Component.translatable("gui.better_spicy_farmers.machine_state." + menu.state()),
                leftPos+5, topPos-13, 0xfff3dfb7, false);
        if (!menu.machine().saucer() && x >= leftPos+8 && x <= leftPos+21 && y >= topPos+17 && y < topPos+70)
            graphics.renderTooltip(font, Component.translatable("tooltip.better_spicy_farmers.kettle_water", menu.second()), x, y);
    }
}
