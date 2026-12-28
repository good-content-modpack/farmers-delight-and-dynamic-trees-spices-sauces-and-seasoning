package com.goodcontent.spicesandseasoning.client;

import com.goodcontent.spicesandseasoning.sauce.create.SauceMachineMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.registries.ForgeRegistries;

/** Real in-game container: ghost ingredient buttons, saved setting and explicit waiting text. */
public final class SauceMachineScreen extends AbstractContainerScreen<SauceMachineMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("spices_and_seasoning", "textures/gui/sauce_machine.png");
    private boolean controlPress;
    public SauceMachineScreen(SauceMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title); imageWidth = 176; imageHeight = 166;
    }
    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 176, 166);
        int max = menu.saucer() ? Math.max(1, menu.fourth())*20 : 1200;
        int barY = topPos + (menu.saucer() ? 44 : 37);
        graphics.fill(leftPos+105, barY, leftPos+105+Math.min(58, 58*menu.progress()/max), barY+3, 0xffb45127);
        if (menu.saucer()) {
            for (int i = 1; i <= 5; i++) {
                graphics.fill(leftPos+35+i*19, topPos+53, leftPos+51+i*19, topPos+70,
                        menu.second() == i ? 0xffb37535 : 0xff4c4140);
                graphics.drawString(font, Integer.toString(i), leftPos+41+i*19, topPos+58, 0xffffffff, false);
            }
        } else {
            int water = 52 * Math.max(0, Math.min(1000, menu.second())) / 1000;
            if (water > 0) graphics.fill(leftPos+8, topPos+69-water, leftPos+20, topPos+69, 0xff397bcc);
            var choices = menu.selections();
            for (int i = 0; i < 6; i++) {
                int left = leftPos+39+i%3*18, top = topPos+55+i/3*13;
                graphics.fill(left, top, left+17, top+12, 0xff4c4140);
                if (i < choices.size()) {
                    var item = ForgeRegistries.ITEMS.getValue(choices.get(i).id());
                    if (item != null) graphics.renderItem(item.getDefaultInstance(), left+1, top-2);
                    String count = Integer.toString(choices.get(i).count());
                    var pose = graphics.pose();
                    pose.pushPose();
                    try {
                        pose.translate(0, 0, 200);
                        graphics.drawString(font, count, left+16-font.width(count), top+3, 0xffffffff, true);
                    } finally { pose.popPose(); }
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
            controlPress = false;
            int localX = (int)x-leftPos, localY = (int)y-topPos;
            if (menu.saucer() && localY >= 53 && localY < 70) {
                for (int i = 1; i <= 5; i++) if (localX >= 35+i*19 && localX < 51+i*19) {
                    return pressControl(i);
                }
            }
            if (!menu.saucer()) for (int i = 0; i < 6; i++) {
                int left = 39+i%3*18, top = 55+i/3*13;
                if (localX >= left && localX < left+17 && localY >= top && localY < top+12) {
                    return pressControl(100+i);
                }
            }
        }
        return super.mouseClicked(x, y, button);
    }
    private boolean pressControl(int id) {
        controlPress = true;
        if (Minecraft.getInstance().gameMode != null) Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu.containerId, id);
        return true;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double deltaX, double deltaY) {
        return button == 0 && controlPress || super.mouseDragged(x, y, button, deltaX, deltaY);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0 && controlPress) {
            controlPress = false;
            return true; // Consume this release even outside the control or over an inventory slot.
        }
        return super.mouseReleased(x, y, button);
    }
    @Override public void render(GuiGraphics graphics, int x, int y, float partial) {
        renderBackground(graphics); super.render(graphics, x, y, partial); renderTooltip(graphics, x, y);
        graphics.fill(leftPos, topPos-15, leftPos+imageWidth, topPos-1, 0xee211d1b);
        graphics.drawString(font, Component.translatable("gui.spices_and_seasoning.machine_state." + menu.state()),
                leftPos+5, topPos-13, 0xfff3dfb7, false);
        if (!menu.saucer() && x >= leftPos+8 && x <= leftPos+21 && y >= topPos+17 && y < topPos+70)
            graphics.renderTooltip(font, Component.translatable("tooltip.spices_and_seasoning.kettle_water", menu.second()), x, y);
    }
}
