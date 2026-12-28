package com.goodcontent.spicesandseasoning.client;

import com.goodcontent.spicesandseasoning.kettle.KettleMenu;
import com.goodcontent.spicesandseasoning.kettle.KettleStirInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Server-authoritative 20-tick hold: leaving/releasing the button stops pulses. */
public final class KettleScreen extends AbstractContainerScreen<KettleMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("spices_and_seasoning", "textures/gui/kettle.png");
    private final KettleStirInput stirring = new KettleStirInput();
    private boolean busy() { return menu.stirOwnership() == KettleStirInput.BUSY; }
    public KettleScreen(KettleMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title); imageWidth = 176; imageHeight = 166;
    }
    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 176, 166);
        int water = 52*menu.inputMb()/1000;
        graphics.fill(leftPos+8, topPos+69-water, leftPos+20, topPos+69, 0xff397bcc);
        graphics.fill(leftPos+104, topPos+25, leftPos+104+24*menu.progress()/1200, topPos+33, 0xffffb449);
        int color = stirring.active() ? 0xffa94d21 : menu.readyToStir() && !busy() ? 0xff704024 : 0xff534842;
        graphics.fill(leftPos+104, topPos+67, leftPos+142, topPos+80, color);
        var label = Component.translatable(busy() ? "gui.spices_and_seasoning.stir_busy" : "gui.spices_and_seasoning.stir");
        graphics.drawString(font, label, leftPos+123 - font.width(label)/2, topPos+70, 0xffffffff, false);
    }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xfff3dfb7, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xfff3dfb7, false);
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && onStir(x, y)) { pulse(stirring.begin(menu.readyToStir(), menu.stirOwnership())); return true; }
        return super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0) pulse(stirring.stop());
        return super.mouseReleased(x, y, button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == 0 && stirring.active()) {
            if (!onStir(x, y)) pulse(stirring.stop());
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }
    private boolean onStir(double x, double y) {
        return x >= leftPos+104 && x < leftPos+142 && y >= topPos+67 && y < topPos+80;
    }
    private void pulse(int action) {
        if (action >= 0 && Minecraft.getInstance().gameMode != null) Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu.containerId, action);
    }
    @Override protected void containerTick() {
        super.containerTick();
        if (!stirring.active()) return;
        var client = Minecraft.getInstance();
        var window = client.getWindow();
        boolean inside = onStir(client.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth(),
                client.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight());
        pulse(stirring.tick(inside, menu.readyToStir(), menu.stirOwnership()));
    }
    @Override public void render(GuiGraphics graphics, int x, int y, float partial) {
        renderBackground(graphics); super.render(graphics, x, y, partial); renderTooltip(graphics, x, y);
        if (x >= leftPos+8 && x < leftPos+21 && y >= topPos+17 && y < topPos+70)
            graphics.renderTooltip(font, Component.translatable("tooltip.spices_and_seasoning.kettle_water", menu.inputMb()), x, y);
        if (x >= leftPos+104 && x < leftPos+142 && y >= topPos+67 && y < topPos+80)
            graphics.renderTooltip(font, Component.translatable("tooltip.spices_and_seasoning.kettle_stir", menu.stirTicks()), x, y);
        if (x >= leftPos+104 && x < leftPos+130 && y >= topPos+25 && y < topPos+34)
            graphics.renderTooltip(font, Component.translatable("tooltip.spices_and_seasoning.kettle_state." + menu.state(), menu.progress()), x, y);
    }
}
