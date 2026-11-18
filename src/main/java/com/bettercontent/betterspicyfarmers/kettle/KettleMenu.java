package com.bettercontent.betterspicyfarmers.kettle;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;

public final class KettleMenu extends AbstractContainerMenu {
    private final KettleBlockEntity kettle;
    private final ContainerData values;
    public KettleMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, inventory, (KettleBlockEntity) inventory.player.level().getBlockEntity(pos), new SimpleContainerData(5));
    }
    public KettleMenu(int id, Inventory inventory, KettleBlockEntity kettle, ContainerData data) {
        super(KettleContent.MENU.get(), id); this.kettle = kettle; values = data;
        for (int i = 0; i < 6; i++) addSlot(new SlotItemHandler(kettle.inventory, i, 44+i%3*18, 17+i/3*18) {
            @Override public boolean mayPickup(Player player) { return !kettle.invalidState(); }
        });
        addSlot(new SlotItemHandler(kettle.inventory, 6, 106, 51) {
            @Override public boolean mayPickup(Player player) { return !kettle.invalidState(); }
        });
        addSlot(new SlotItemHandler(kettle.inventory, 7, 142, 51) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return !kettle.invalidState(); }
        });
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, col + row*9 + 9, 8+col*18, 84+row*18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8+col*18, 142));
        addDataSlots(data);
    }
    public KettleBlockEntity kettle() { return kettle; }
    public int progress() { return values.get(0); }
    public int inputMb() { return values.get(1); }
    public int outputBottles() { return values.get(2); }
    public int stirTicks() { return values.get(3); }
    public int state() { return values.get(4); }
    @Override public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id > 2 || !stillValid(player)) return false;
        kettle.stir(player, id); return true;
    }
    @Override public boolean stillValid(Player player) {
        return kettle != null && kettle.getLevel() != null
                && stillValid(ContainerLevelAccess.create(kettle.getLevel(), kettle.getBlockPos()), player, KettleContent.KETTLE.get());
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || kettle.invalidState()) return ItemStack.EMPTY;
        Slot slot = slots.get(index); if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack source = slot.getItem(), copy = source.copy();
        if (index < 8) { if (!moveItemStackTo(source, 8, 44, true)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(source, 0, 7, false)) return ItemStack.EMPTY;
        if (source.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, source); return copy;
    }
}
