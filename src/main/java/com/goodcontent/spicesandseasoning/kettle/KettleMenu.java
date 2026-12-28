package com.goodcontent.spicesandseasoning.kettle;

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

public final class KettleMenu extends AbstractContainerMenu {
    @Nullable private final KettleBlockEntity kettle;
    private final ContainerData values;
    private final net.minecraft.world.inventory.DataSlot stirOwnership;
    public KettleMenu(int id, Inventory inventory, BlockPos packetPos) {
        // The open packet may arrive before a chunk or after a replacement. Slot and
        // data packets populate this separate client preview, not the block entity.
        this(id, inventory, null, new ItemStackHandler(8) {
            @Override public boolean isItemValid(int slot, ItemStack stack) { return KettleBlockEntity.acceptsInput(slot, stack); }
        }, new SimpleContainerData(5));
    }
    public KettleMenu(int id, Inventory inventory, KettleBlockEntity kettle, ContainerData data) {
        this(id, inventory, kettle, kettle.inventory, data);
    }
    private KettleMenu(int id, Inventory inventory, @Nullable KettleBlockEntity kettle, ItemStackHandler contents, ContainerData data) {
        super(KettleContent.MENU.get(), id); this.kettle = kettle; values = data;
        for (int i = 0; i < 6; i++) addSlot(new SlotItemHandler(contents, i, 44+i%3*18, 17+i/3*18) {
            @Override public boolean mayPickup(Player player) { return !invalidState(); }
        });
        addSlot(new SlotItemHandler(contents, 6, 106, 51) {
            @Override public boolean mayPickup(Player player) { return !invalidState(); }
        });
        addSlot(new SlotItemHandler(contents, 7, 142, 51) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return !invalidState(); }
        });
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, col + row*9 + 9, 8+col*18, 84+row*18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8+col*18, 142));
        addDataSlots(data);
        stirOwnership = kettle == null ? net.minecraft.world.inventory.DataSlot.standalone() : new net.minecraft.world.inventory.DataSlot() {
            @Override public int get() { return kettle.stirOwnership(inventory.player); }
            @Override public void set(int ignored) { /* authoritative per viewer */ }
        };
        addDataSlot(stirOwnership);
    }
    @Nullable public KettleBlockEntity kettle() { return kettle; }
    private boolean invalidState() { return kettle == null ? state() == 5 : kettle.invalidState(); }
    public int progress() { return values.get(0); }
    public int inputMb() { return values.get(1); }
    public int outputBottles() { return values.get(2); }
    public int stirTicks() { return values.get(3); }
    public int state() { return values.get(4); }
    public boolean readyToStir() { return state() == 1; }
    public int stirOwnership() { return stirOwnership.get(); }
    @Override public boolean clickMenuButton(Player player, int id) {
        if (kettle == null || id < 0 || id > 2 || !stillValid(player)) return false;
        kettle.stir(player, id); return true;
    }
    @Override public boolean stillValid(Player player) {
        if (kettle == null) return player.level().isClientSide;
        return !kettle.isRemoved() && kettle.getLevel() == player.level()
                && player.level().getBlockEntity(kettle.getBlockPos()) == kettle
                && stillValid(ContainerLevelAccess.create(player.level(), kettle.getBlockPos()), player, KettleContent.KETTLE.get());
    }
    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (stillValid(player) && !invalidState()) super.clicked(slot, button, type, player);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !stillValid(player) || invalidState()) return ItemStack.EMPTY;
        Slot slot = slots.get(index); if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack source = slot.getItem(), copy = source.copy();
        if (index < 8) { if (!moveItemStackTo(source, 8, 44, true)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(source, 0, 7, false)) return ItemStack.EMPTY;
        if (source.isEmpty()) slot.set(ItemStack.EMPTY);
        else if (index < 8) slot.set(source.copy()); // Notify the real handler, not SlotItemHandler's dummy container.
        else slot.setChanged();
        slot.onTake(player, source); return copy;
    }
}
