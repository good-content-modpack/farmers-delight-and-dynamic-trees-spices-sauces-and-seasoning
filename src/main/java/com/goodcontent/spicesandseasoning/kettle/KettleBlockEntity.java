package com.goodcontent.spicesandseasoning.kettle;

import com.goodcontent.spicesandseasoning.api.SpiceCatalog;
import com.goodcontent.spicesandseasoning.sauce.SauceBottleItem;
import com.goodcontent.spicesandseasoning.sauce.SauceComposition;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.registries.ForgeRegistries;

/** Player-operated, escrowed batch. Manual slots and water have NO external capability. */
public final class KettleBlockEntity extends BlockEntity implements MenuProvider {
    public final MachineSavedInputs.Inventory inventory = new MachineSavedInputs.Inventory(8) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return acceptsInput(slot, stack); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == 7 ? stack : super.insertItem(slot, stack, simulate);
        }
    };
    public final FluidTank water = new FluidTank(1000, f -> f.getFluid() == Fluids.WATER && !f.hasTag()) {
        @Override protected void onContentsChanged() { setChanged(); }
    };
    private ReservedSauceBatch batch;
    private CompoundTag corrupt;
    private boolean recoveryDropped;
    private int stirTicks;
    private long lastHeartbeat = Long.MIN_VALUE;
    private int actor = -1;
    private Player holdingPlayer;
    private Hold hold;
    private record Preview(List<KettleBatch.SlotInput> slots, SauceComposition composition) {}
    private record Hold(List<ItemStack> inputs, SauceComposition composition) {}
    public final ContainerData data = new ContainerData() {
        @Override public int get(int i) { return switch (i) {
            case 0 -> batch == null ? 0 : batch.progress(); case 1 -> water.getFluidAmount();
            case 2 -> inventory.getStackInSlot(7).getCount(); case 3 -> stirTicks;
            case 4 -> invalidState() ? 5 : batch != null && batch.finished() ? 4
                    : batch != null && !heated() ? 3 : batch != null ? 2 : canStart() ? 1 : 0;
            default -> 0;
        }; }
        @Override public void set(int i, int value) { /* server-authoritative */ }
        @Override public int getCount() { return 5; }
    };
    public KettleBlockEntity(BlockPos pos, BlockState state) { super(KettleContent.ENTITY.get(), pos, state); }
    static boolean acceptsInput(int slot, ItemStack stack) {
        if (slot >= 0 && slot < 6) return ingredient(stack);
        return slot == 6 && stack.is(Items.GLASS_BOTTLE) && !stack.hasTag();
    }
    public static boolean ingredient(ItemStack stack) {
        if (stack.isEmpty() || stack.hasTag()) return false;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && SpiceCatalog.preparations().containsKey(id.toString());
    }
    public static boolean heated(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(Blocks.MAGMA_BLOCK) || below.is(Blocks.LAVA)
                || (below.is(Blocks.CAMPFIRE) || below.is(Blocks.SOUL_CAMPFIRE))
                && below.hasProperty(BlockStateProperties.LIT) && below.getValue(BlockStateProperties.LIT);
    }
    private boolean heated() { return level != null && heated(level, worldPosition); }
    private Preview preview() {
        var preparations = SpiceCatalog.preparations();
        List<KettleBatch.SlotInput> slots = new ArrayList<>();
        boolean any = false;
        for (int i = 0; i < 6; i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (stack.isEmpty()) { slots.add(new KettleBatch.SlotInput("!empty", 1, 0)); continue; }
            if (stack.hasTag() || stack.getCount() > Math.min(64, stack.getMaxStackSize())) return null;
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
            var equivalent = id == null ? null : preparations.get(id.toString());
            if (equivalent == null) return null;
            slots.add(new KettleBatch.SlotInput(equivalent.rootId(), equivalent.rootEquivalents(), stack.getCount()));
            any = true;
        }
        if (!any) return null;
        try { return new Preview(List.copyOf(slots), SauceComposition.of(slots,
                slots.stream().map(KettleBatch.SlotInput::count).toList(), SpiceCatalog.roots())); }
        catch (RuntimeException invalid) { return null; }
    }
    private boolean roomFor(ItemStack products) {
        ItemStack output = inventory.getStackInSlot(7);
        return output.isEmpty() || ItemStack.isSameItemSameTags(output, products)
                && output.getCount() <= Math.min(output.getMaxStackSize(), inventory.getSlotLimit(7)) - products.getCount();
    }
    public boolean canStart() { return !invalidState() && batch == null && canStart(preview()); }
    private boolean canStart(Preview recipe) {
        ItemStack glass = inventory.getStackInSlot(6);
        return !invalidState() && batch == null && recipe != null && water.getFluidAmount() == 1000
                && water.getFluid().getFluid() == Fluids.WATER && !water.getFluid().hasTag()
                && inventory.isItemValid(6, glass) && glass.getCount() >= 4
                && roomFor(SauceBottleItem.full(recipe.composition(), 4));
    }
    private Hold hold(Preview recipe) {
        var snapshot = new ArrayList<ItemStack>(7);
        for (int i = 0; i < 7; i++) snapshot.add(inventory.getStackInSlot(i).copy());
        return new Hold(List.copyOf(snapshot), recipe.composition());
    }
    private boolean matchesHold(Preview recipe) {
        if (hold == null || !hold.composition().equals(recipe.composition())) return false;
        for (int i = 0; i < 7; i++) if (!ItemStack.matches(hold.inputs().get(i), inventory.getStackInSlot(i))) return false;
        return true;
    }
    int stirOwnership(Player viewer) {
        return actor == -1 ? KettleStirInput.FREE : holdingPlayer == viewer ? KettleStirInput.OWNED : KettleStirInput.BUSY;
    }
    /** Press/heartbeat/release never advances progress; only actual server ticks can complete the hold. */
    public void stir(Player player, int action) {
        if (level == null || level.isClientSide || !(player.containerMenu instanceof KettleMenu menu)
                || menu.kettle() != this || !menu.stillValid(player) || player.isSpectator()) return;
        if (action == 2) {
            if (holdingPlayer == player) clearHold();
            return;
        }
        if ((actor != -1 && holdingPlayer != player) || action < 0 || action > 1 || actor == -1 && action != 0) return;
        var recipe = preview();
        if (!canStart(recipe) || (actor != -1 && !matchesHold(recipe))) {
            if (actor != -1) clearHold();
            return;
        }
        if (action == 0 && actor == -1) {
            actor = player.getId(); holdingPlayer = player; stirTicks = 0; hold = hold(recipe);
        } else if (actor != player.getId()) return;
        lastHeartbeat = level.getGameTime(); setChanged();
    }
    private void clearHold() { actor = -1; holdingPlayer = null; hold = null; stirTicks = 0; lastHeartbeat = Long.MIN_VALUE; setChanged(); }
    public boolean reserve() { return reserve(preview()); }
    private boolean reserve(Preview recipe) {
        if (!canStart(recipe)) return false;
        List<ItemStack> reserved = new ArrayList<>();
        for (int i = 0; i < 6; i++) reserved.add(inventory.getStackInSlot(i).copy());
        ReservedSauceBatch paid = new ReservedSauceBatch(reserved, new ItemStack(Items.GLASS_BOTTLE, 4),
                1000, recipe.composition(), recipe.slots(), 0, false);
        // No external capabilities exist, so there is no intervening handler callback between preflight and commit.
        for (int i = 0; i < 6; i++) inventory.setStackInSlot(i, ItemStack.EMPTY);
        ItemStack bottles = inventory.getStackInSlot(6).copy(); bottles.shrink(4);
        inventory.setStackInSlot(6, bottles);
        water.drain(1000, IFluidHandler.FluidAction.EXECUTE);
        batch = paid; setChanged(); return true;
    }
    public static void tick(Level level, BlockPos pos, BlockState state, KettleBlockEntity kettle) {
        if (level.isClientSide) return;
        if (kettle.actor != -1) {
            var player = kettle.holdingPlayer;
            var recipe = kettle.preview();
            if (player == null || player.getId() != kettle.actor || !(player.containerMenu instanceof KettleMenu menu)
                    || menu.kettle() != kettle || !menu.stillValid(player) || player.isSpectator()
                    || level.getGameTime() - kettle.lastHeartbeat > 3 || !kettle.canStart(recipe) || !kettle.matchesHold(recipe)) kettle.clearHold();
            else if (++kettle.stirTicks >= 20) { kettle.reserve(recipe); kettle.clearHold(); }
            else kettle.setChanged();
        }
        if (kettle.invalidState() || kettle.batch == null) { kettle.updateVisual(); return; }
        if (!kettle.batch.finished() && heated(level, pos)) { kettle.batch = kettle.batch.advance(1); kettle.setChanged(); }
        if (kettle.batch.finished() && kettle.roomFor(kettle.batch.products())) {
            ItemStack products = kettle.batch.products();
            ItemStack output = kettle.inventory.getStackInSlot(7).copy();
            if (output.isEmpty()) output = products;
            else output.grow(products.getCount());
            kettle.inventory.setStackInSlot(7, output);
            kettle.batch = null; kettle.setChanged();
        }
        kettle.updateVisual();
    }
    private void updateVisual() {
        if (level == null || !(getBlockState().getBlock() instanceof KettleBlock)) return;
        int stage = invalidState() ? 2 : batch != null ? batch.finished() ? 3 : heated() ? 1 : 2
                : inventory.getStackInSlot(7).isEmpty() ? 0 : 3;
        if (getBlockState().getValue(KettleBlock.STAGE) != stage)
            level.setBlock(worldPosition, getBlockState().setValue(KettleBlock.STAGE, stage), 2);
    }
    /** Cancellation returns every item and the exact water; a finished batch drops only product. */
    public List<ItemStack> salvage() {
        List<ItemStack> drops = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) drops.add(stack.copy());
            inventory.setStackInSlot(i, ItemStack.EMPTY);
        }
        if (batch != null) {
            if (batch.finished()) drops.add(batch.products());
            else {
                for (ItemStack stack : batch.ingredients()) if (!stack.isEmpty()) drops.add(stack.copy());
                drops.add(batch.bottles().copy());
                drops.add(RecoveryFlaskItem.containing(batch.waterMb()));
            }
            batch = null;
        }
        if (!water.isEmpty()) drops.add(RecoveryFlaskItem.containing(water.getFluidAmount()));
        water.drain(1000, IFluidHandler.FluidAction.EXECUTE);
        if (invalidState()) {
            // Only the opaque remainder travels with the recovery block; live assets were just refunded.
            ItemStack recovery = new ItemStack(KettleContent.KETTLE_ITEM.get());
            recovery.getOrCreateTagElement("BlockEntityTag").put("Corrupt", corrupt.copy());
            drops.add(recovery); recoveryDropped = true; corrupt = null;
        }
        return drops;
    }
    public ReservedSauceBatch batch() { return batch; }
    public boolean invalidState() { return corrupt != null; }
    boolean hasRecoveryDrop() { return invalidState() || recoveryDropped; }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT()); tag.put("Water", water.writeToNBT(new CompoundTag()));
        if (batch != null) tag.put("Batch", batch.save());
        if (invalidState()) tag.put("Corrupt", corrupt.copy());
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        corrupt = MachineSavedInputs.opaque(tag.get("Corrupt"));
        recoveryDropped = false;
        if (!inventory.loadSaved(tag.get("Inventory"), (slot, stack) -> slot == 7
                ? SauceBottleItem.read(stack).filter(value -> value.remainingDoses() == 5).isPresent()
                : inventory.isItemValid(slot, stack)))
            corrupt = MachineSavedInputs.preserve(corrupt, "Inventory", tag.get("Inventory"));
        if (!MachineSavedInputs.loadWater(water, tag.get("Water")))
            corrupt = MachineSavedInputs.preserve(corrupt, "Water", tag.get("Water"));
        batch = null; stirTicks = 0; actor = -1; holdingPlayer = null; hold = null; lastHeartbeat = Long.MIN_VALUE;
        if (tag.contains("Batch")) {
            if (tag.get("Batch") instanceof CompoundTag raw) batch = ReservedSauceBatch.read(raw).orElse(null);
            if (batch == null) corrupt = MachineSavedInputs.preserve(corrupt, "Batch", tag.get("Batch"));
        }
    }
    @Override public Component getDisplayName() { return Component.translatable("container.spices_and_seasoning.kettle"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) { return new KettleMenu(id, inv, this, data); }
}
