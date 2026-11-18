package com.bettercontent.betterspicyfarmers.client;

import com.bettercontent.betterspicyfarmers.kettle.KettleMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Server-authoritative 20-tick hold: leaving/releasing the button stops pulses. */
public final class KettleScreen extends AbstractContainerScreen<KettleMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("better_spicy_farmers", "textures/gui/kettle.png");
    private boolean stirring;
    public KettleScreen(KettleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title); imageWidth = 176; imageHeight = 166;
    }
    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 176, 166);
        int water = 52*menu.inputMb()/1000;
        graphics.fill(leftPos+8, topPos+69-water, leftPos+20, topPos+69, 0xff397bcc);
        graphics.fill(leftPos+104, topPos+25, leftPos+104+24*menu.progress()/1200, topPos+33, 0xffffb449);
        graphics.fill(leftPos+104, topPos+67, leftPos+142, topPos+80, stirring ? 0xffa94d21 : 0xff704024);
        graphics.drawString(font, Component.translatable("gui.better_spicy_farmers.stir"), leftPos+108, topPos+70, 0xffffffff, false);
    }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xfff3dfb7, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xfff3dfb7, false);
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && onStir(x, y)) { stirring = true; pulse(0); return true; }
        return super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0 && stirring) { stirring = false; pulse(2); }
        return super.mouseReleased(x, y, button);
    }
    private boolean onStir(double x, double y) {
        return x >= leftPos+104 && x < leftPos+142 && y >= topPos+67 && y < topPos+80;
    }
    private void pulse(int action) {
        if (Minecraft.getInstance().gameMode != null) Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu.containerId, action);
    }
    @Override protected void containerTick() {
        super.containerTick();
        if (stirring && onStir(Minecraft.getInstance().mouseHandler.xpos() * Minecraft.getInstance().getWindow().getGuiScaledWidth()
                / Minecraft.getInstance().getWindow().getScreenWidth(),
                Minecraft.getInstance().mouseHandler.ypos() * Minecraft.getInstance().getWindow().getGuiScaledHeight()
                / Minecraft.getInstance().getWindow().getScreenHeight())) pulse(1);
        else if (stirring) { stirring = false; pulse(2); }
    }
    @Override public void render(GuiGraphics graphics, int x, int y, float partial) {
        renderBackground(graphics); super.render(graphics, x, y, partial); renderTooltip(graphics, x, y);
        if (x >= leftPos+8 && x < leftPos+21 && y >= topPos+17 && y < topPos+70)
            graphics.renderTooltip(font, Component.translatable("tooltip.better_spicy_farmers.kettle_water", menu.inputMb()), x, y);
        if (x >= leftPos+104 && x < leftPos+142 && y >= topPos+67 && y < topPos+80)
            graphics.renderTooltip(font, Component.translatable("tooltip.better_spicy_farmers.kettle_stir", menu.stirTicks()), x, y);
        if (x >= leftPos+104 && x < leftPos+130 && y >= topPos+25 && y < topPos+34)
            graphics.renderTooltip(font, Component.translatable("tooltip.better_spicy_farmers.kettle_state." + menu.state(), menu.progress()), x, y);
    }
}
