package com.bettercontent.betterspicyfarmers.sauce.create;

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

/** Server validates all ghost edits and settings against the open menu and block reach. */
public final class SauceMachineMenu extends AbstractContainerMenu {
    private final SauceMachineEntity entity;
    private final ContainerData data;
    private final int machineSlots;
    public SauceMachineMenu(int id, Inventory inv, BlockPos pos, boolean saucer) {
        this(id, inv, (SauceMachineEntity) inv.player.level().getBlockEntity(pos), new SimpleContainerData(4));
    }
    public SauceMachineMenu(int id, Inventory inv, SauceMachineEntity entity, ContainerData data) {
        super(entity.saucer() ? SauceMachineContent.SAUCER_MENU.get() : SauceMachineContent.MAKER_MENU.get(), id);
        this.entity = entity; this.data = data;
        if (entity.saucer()) {
            addSlot(new SlotItemHandler(entity.inventory, 0, 44, 24));
            addSlot(new SlotItemHandler(entity.inventory, 1, 64, 24));
            addSlot(new SlotItemHandler(entity.inventory, 2, 84, 24) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player player) { return !entity.busySaucer() && !entity.invalidState(); }
            });
            for (int i = 3; i <= 4; i++) addSlot(new SlotItemHandler(entity.inventory, i, 124+(i-3)*19, 24) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
            machineSlots = 5;
        } else {
            for (int i = 0; i < 6; i++) addSlot(new SlotItemHandler(entity.inventory, i, 39+i%3*18, 17+i/3*18));
            addSlot(new SlotItemHandler(entity.inventory, 6, 106, 52));
            for (int i = 7; i <= 8; i++) addSlot(new SlotItemHandler(entity.inventory, i, 128+(i-7)*19, 52) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
            machineSlots = 9;
        }
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inv, col + row*9 + 9, 8+col*18, 84+row*18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 8+col*18, 142));
        addDataSlots(data);
    }
    public SauceMachineEntity machine() { return entity; }
    public int progress() { return data.get(0); }
    public int second() { return data.get(1); }
    public int state() { return data.get(2); }
    public int fourth() { return data.get(3); }
    @Override public boolean clickMenuButton(Player player, int id) {
        if (!stillValid(player) || entity.invalidState() || player.isSpectator()) return false;
        if (entity.saucer()) return id >= 1 && id <= 5 && entity.setSetting(id);
        if (id >= 100 && id < 106) return entity.setGhostFromHand(id-100, getCarried());
        return false;
    }
    @Override public boolean stillValid(Player player) {
        return entity.getLevel() != null && stillValid(ContainerLevelAccess.create(entity.getLevel(), entity.getBlockPos()),
                player, entity.saucer() ? SauceMachineContent.SAUCER.get() : SauceMachineContent.MAKER.get());
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || entity.invalidState()) return ItemStack.EMPTY;
        Slot slot = slots.get(index); if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack source = slot.getItem(), copy = source.copy();
        if (index < machineSlots) { if (!moveItemStackTo(source, machineSlots, slots.size(), true)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(source, 0, machineSlots, false)) return ItemStack.EMPTY;
        if (source.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, source); return copy;
    }
}
