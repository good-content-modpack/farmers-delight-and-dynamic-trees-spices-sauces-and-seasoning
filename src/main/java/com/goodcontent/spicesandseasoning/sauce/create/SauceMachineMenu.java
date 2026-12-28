package com.goodcontent.spicesandseasoning.sauce.create;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/** Server validates all ghost edits and settings against the open menu and block reach. */
public final class SauceMachineMenu extends AbstractContainerMenu {
    @Nullable private final SauceMachineEntity serverEntity;
    private final BlockPos pos;
    private final Inventory playerInventory;
    private final boolean saucer;
    private final ContainerData data;
    private final int machineSlots;
    public SauceMachineMenu(int id, Inventory inv, BlockPos pos, boolean saucer) {
        this(id, inv, pos, saucer, null, new ItemStackHandler(saucer ? 5 : 9) {
            @Override public boolean isItemValid(int slot, ItemStack stack) { return SauceMachineEntity.acceptsInput(saucer, slot, stack); }
        }, new SimpleContainerData(4));
    }
    public SauceMachineMenu(int id, Inventory inv, SauceMachineEntity entity, ContainerData data) {
        this(id, inv, entity.getBlockPos(), entity.saucer(), entity, entity.inventory, data);
    }
    private SauceMachineMenu(int id, Inventory inv, BlockPos pos, boolean saucer, @Nullable SauceMachineEntity entity,
                             ItemStackHandler contents, ContainerData data) {
        super(saucer ? SauceMachineContent.SAUCER_MENU.get() : SauceMachineContent.MAKER_MENU.get(), id);
        this.serverEntity = entity; this.pos = pos; this.playerInventory = inv; this.saucer = saucer; this.data = data;
        if (saucer) {
            addSlot(new SlotItemHandler(contents, 0, 44, 24));
            addSlot(new SlotItemHandler(contents, 1, 64, 24));
            addSlot(new SlotItemHandler(contents, 2, 84, 24) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player player) {
                    return serverEntity == null ? fourth() == 0 : !serverEntity.busySaucer() && !serverEntity.invalidState();
                }
            });
            for (int i = 3; i <= 4; i++) addSlot(new SlotItemHandler(contents, i, 124+(i-3)*19, 24) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
            machineSlots = 5;
        } else {
            for (int i = 0; i < 6; i++) addSlot(new SlotItemHandler(contents, i, 39+i%3*18, 17+i/3*18));
            addSlot(new SlotItemHandler(contents, 6, 106, 52));
            for (int i = 7; i <= 8; i++) addSlot(new SlotItemHandler(contents, i, 128+(i-7)*19, 52) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
            machineSlots = 9;
        }
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inv, col + row*9 + 9, 8+col*18, 84+row*18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 8+col*18, 142));
        addDataSlots(data);
    }
    public boolean saucer() { return saucer; }
    public List<SauceMachineEntity.Selection> selections() {
        if (serverEntity != null) return serverEntity.selections();
        // Ghosts arrive in block-entity updates, separately from slot/data packets. Do not bind slots to that entity.
        return playerInventory.player.level().getBlockEntity(pos) instanceof SauceMachineEntity machine
                && machine.saucer() == saucer && !machine.isRemoved() ? machine.selections() : List.of();
    }
    public int progress() { return data.get(0); }
    public int second() { return data.get(1); }
    public int state() { return data.get(2); }
    public int fourth() { return data.get(3); }
    @Override public boolean clickMenuButton(Player player, int id) {
        if (serverEntity == null || !stillValid(player) || serverEntity.invalidState() || player.isSpectator()) return false;
        if (saucer) return id >= 1 && id <= 5 && serverEntity.setSetting(id);
        if (id >= 100 && id < 106) return serverEntity.setGhostFromHand(id-100, getCarried());
        return false;
    }
    @Override public boolean stillValid(Player player) {
        if (serverEntity == null) return player.level().isClientSide;
        return !serverEntity.isRemoved() && serverEntity.getLevel() == player.level()
                && player.level().getBlockEntity(pos) == serverEntity
                && stillValid(ContainerLevelAccess.create(player.level(), pos),
                player, saucer ? SauceMachineContent.SAUCER.get() : SauceMachineContent.MAKER.get());
    }
    private boolean canClick(Player player) { return stillValid(player) && (serverEntity == null || !serverEntity.invalidState()); }
    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (canClick(player)) super.clicked(slot, button, type, player);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !canClick(player)) return ItemStack.EMPTY;
        Slot slot = slots.get(index); if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack source = slot.getItem(), copy = source.copy();
        if (index < machineSlots) { if (!moveItemStackTo(source, machineSlots, slots.size(), true)) return ItemStack.EMPTY; }
        // Vanilla's matching-stack merge bypasses Slot.mayPlace; never visit active or output slots.
        else if (!moveItemStackTo(source, 0, saucer ? 2 : 7, false)) return ItemStack.EMPTY;
        if (source.isEmpty()) slot.set(ItemStack.EMPTY);
        else if (index < machineSlots) slot.set(source.copy()); // Persist even a partially extracted stack.
        else slot.setChanged();
        slot.onTake(player, source); return copy;
    }
}
