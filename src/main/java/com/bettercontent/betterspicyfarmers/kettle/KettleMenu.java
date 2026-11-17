package com.bettercontent.betterspicyfarmers.kettle;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;

public final class KettleMenu extends AbstractContainerMenu {
    private final KettleBlockEntity kettle;
    private final ContainerData values;
    public KettleMenu(int id,Inventory inventory,BlockPos pos) {
        this(id,inventory,(KettleBlockEntity)inventory.player.level().getBlockEntity(pos),new SimpleContainerData(5));
    }
    public KettleMenu(int id,Inventory inventory,KettleBlockEntity kettle,ContainerData data) {
        super(KettleContent.MENU.get(),id); this.kettle=kettle; values=data;
        for(int slot=0;slot<6;slot++) addSlot(new SlotItemHandler(kettle.ingredients,slot,44+slot%3*18,17+slot/3*18));
        for(int row=0;row<3;row++) for(int col=0;col<9;col++) addSlot(new Slot(inventory,col+row*9+9,8+col*18,84+row*18));
        for(int col=0;col<9;col++) addSlot(new Slot(inventory,col,8+col*18,142));
        addDataSlots(data);
    }
    public int progress() { return values.get(0); }
    public int inputMb() { return values.get(1); }
    public int outputMb() { return values.get(2); }
    public int previewItems() { return values.get(3); }
    public double previewDoseUnits() { return values.get(4) / 1000.0; }
    @Override public boolean stillValid(Player player) {
        return stillValid(ContainerLevelAccess.create(kettle.getLevel(),kettle.getBlockPos()),player,KettleContent.KETTLE.get());
    }
    @Override public ItemStack quickMoveStack(Player player,int index) {
        if(index<0 || index>=slots.size()) return ItemStack.EMPTY;
        Slot slot=slots.get(index); if(!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack original=slot.getItem(), copy=original.copy();
        if(index<6) { if(!moveItemStackTo(original,6,42,true)) return ItemStack.EMPTY; }
        else if(!moveItemStackTo(original,0,6,false)) return ItemStack.EMPTY;
        if(original.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player,original); return copy;
    }
}
