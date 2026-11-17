package com.bettercontent.betterspicyfarmers.client;

import com.bettercontent.betterspicyfarmers.kettle.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Dedicated kettle view: exact tank volumes and paused/blocked batch progress. */
public final class KettleScreen extends AbstractContainerScreen<KettleMenu> {
    private static final ResourceLocation TEXTURE=new ResourceLocation("better_spicy_farmers","textures/gui/kettle.png");
    public KettleScreen(KettleMenu menu,Inventory inventory,Component title) { super(menu,inventory,title); imageWidth=176; imageHeight=166; }
    @Override protected void renderBg(GuiGraphics graphics,float partial,int mouseX,int mouseY) {
        graphics.blit(TEXTURE,leftPos,topPos,0,0,imageWidth,imageHeight,176,166);
        int water=52*menu.inputMb()/1000, sauce=52*menu.outputMb()/1000;
        graphics.fill(leftPos+8,topPos+69-water,leftPos+20,topPos+69,0xff397bcc);
        graphics.fill(leftPos+152,topPos+69-sauce,leftPos+164,topPos+69,0xffb34e2a);
        graphics.fill(leftPos+104,topPos+25,leftPos+104+24*menu.progress()/1200,topPos+33,0xffffb449);
    }
    @Override public void render(GuiGraphics graphics,int x,int y,float partial) {
        renderBackground(graphics); super.render(graphics,x,y,partial); renderTooltip(graphics,x,y);
        if(x>=leftPos+8 && x<leftPos+21 && y>=topPos+17 && y<topPos+70)
            graphics.renderTooltip(font,Component.translatable("tooltip.better_spicy_farmers.kettle_water",menu.inputMb()),x,y);
        if(x>=leftPos+152 && x<leftPos+165 && y>=topPos+17 && y<topPos+70)
            graphics.renderTooltip(font,Component.translatable("tooltip.better_spicy_farmers.kettle_output",menu.outputMb()),x,y);
        if(x>=leftPos+104 && x<leftPos+129 && y>=topPos+25 && y<topPos+34)
            graphics.renderTooltip(font,Component.literal("Mixture: " + menu.previewItems() + " ingredients; "
                    + (menu.previewDoseUnits() >= 32.767 ? "at least 32.767" : java.lang.String.format(java.util.Locale.ROOT,"%.3f",menu.previewDoseUnits()))
                    + " spice units / 50 mB; " + menu.progress() + "/1200 heated ticks"),x,y);
    }
}
