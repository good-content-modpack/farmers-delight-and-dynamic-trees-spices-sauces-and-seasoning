package com.goodcontent.spicesandseasoning.sauce.create;

import com.goodcontent.spicesandseasoning.api.SpiceCatalog;
import com.goodcontent.spicesandseasoning.kettle.KettleBatch;
import com.goodcontent.spicesandseasoning.kettle.KettleBlockEntity;
import com.goodcontent.spicesandseasoning.kettle.MachineSavedInputs;
import com.goodcontent.spicesandseasoning.kettle.RecoveryFlaskItem;
import com.goodcontent.spicesandseasoning.kettle.ReservedSauceBatch;
import com.goodcontent.spicesandseasoning.sauce.SauceBottleData;
import com.goodcontent.spicesandseasoning.sauce.SauceBottleItem;
import com.goodcontent.spicesandseasoning.sauce.SauceComposition;
import com.goodcontent.spicesandseasoning.seasoning.PlacedFoodAdapters;
import com.goodcontent.spicesandseasoning.seasoning.SeasoningDose;
import com.goodcontent.spicesandseasoning.seasoning.SeasoningNbt;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

/** Create-linked machines, never initialized in the no-Create mod path. */
public final class SauceMachineEntity extends KineticBlockEntity implements MenuProvider {
    public record Selection(ResourceLocation id, int count) {
        public Selection { if (id == null || count < 1 || count > 64) throw new IllegalArgumentException("Invalid ghost selection"); }
    }
    private final boolean saucer;
    /** Maker: 0..5 ingredients, 6 bottles, 7 product, 8 returned buckets.
     * Saucer: 0 food, 1 bottle supply, 2 active partial, 3 food out, 4 empty glass. */
    public final MachineSavedInputs.Inventory inventory = new MachineSavedInputs.Inventory(9) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return acceptsInput(saucer, slot, stack); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    public final FluidTank water = new FluidTank(1000, stack -> stack.getFluid() == Fluids.WATER && !stack.hasTag()) {
        @Override protected void onContentsChanged() { setChanged(); }
    };
    private List<Selection> ghost = List.of();
    private ReservedSauceBatch batch;
    private SaucerJob job;
    private CompoundTag corrupt;
    private boolean recoveryDropped;
    private int workRemainder;
    private int setting = 1;
    private String waiting = "missing_recipe";
    public final ContainerData data = new ContainerData() {
        @Override public int get(int i) { return switch (i) {
            case 0 -> saucer ? job == null ? 0 : job.progress() : batch == null ? 0 : batch.progress();
            case 1 -> saucer ? setting : water.getFluidAmount();
            case 2 -> waitingCode(); case 3 -> saucer ? job == null ? 0 : job.doses() : inventory.getStackInSlot(7).getCount();
            default -> 0;
        }; }
        @Override public void set(int i, int value) { /* read-only server state */ }
        @Override public int getCount() { return 4; }
    };
    private int waitingCode() { return switch (waiting) {
        case "ready" -> 0; case "working" -> 1; case "missing_ingredients", "missing_food" -> 2;
        case "missing_water" -> 3; case "missing_bottles" -> 4; case "no_heat" -> 5;
        case "no_rotation" -> 6; case "overstressed" -> 7; case "blocked_output" -> 8;
        case "full_seasoning" -> 9; case "invalid_data", "invalid_ingredients" -> 10;
        case "redstone" -> 11; case "different_sauce" -> 12; default -> 13;
    }; }
    private LazyOptional<IItemHandler> top = LazyOptional.of(() -> new Port(Direction.UP));
    private LazyOptional<IItemHandler> side = LazyOptional.of(() -> new Port(Direction.NORTH));
    private LazyOptional<IItemHandler> bottom = LazyOptional.of(() -> new Port(Direction.DOWN));
    private LazyOptional<IFluidHandler> fluid = LazyOptional.of(() -> new WaterPort());
    public SauceMachineEntity(BlockPos pos, BlockState state) {
        super(((SauceMachineBlock) state.getBlock()).saucer() ? SauceMachineContent.SAUCER_ENTITY.get()
                : SauceMachineContent.MAKER_ENTITY.get(), pos, state);
        saucer = ((SauceMachineBlock) state.getBlock()).saucer();
    }
    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}
    @Override public float calculateStressApplied() {
        // Pinned Create 6.0.8 stores this value for network diagnostics and stress re-evaluation.
        lastStressApplied = saucer ? 4 : 8;
        return lastStressApplied;
    }
    static boolean acceptsInput(boolean saucer, int slot, ItemStack stack) {
        if (saucer) return slot == 0 && saucerFood(stack)
                || slot == 1 && SauceBottleItem.read(stack).isPresent();
        return slot >= 0 && slot < 6 && KettleBlockEntity.ingredient(stack)
                || slot == 6 && stack.is(Items.GLASS_BOTTLE) && !stack.hasTag();
    }
    private static boolean saucerFood(ItemStack stack) {
        return !stack.isEmpty() && (stack.isEdible() || PlacedFoodAdapters.isSupportedItem(stack));
    }
    public boolean saucer() { return saucer; }
    public int setting() { return setting; }
    public String waiting() { return waiting; }
    public ReservedSauceBatch batch() { return batch; }
    public List<Selection> selections() { return ghost; }
    /** Ghost ID/count only, duplicate selections coalesce; active escrow is never touched by edits. */
    public boolean configure(List<Selection> requested) {
        if (saucer || requested == null || requested.size() > 6) return false;
        try {
            java.util.LinkedHashMap<ResourceLocation,Integer> aggregated = new java.util.LinkedHashMap<>();
            for (Selection selection : requested) {
                if (selection == null || !SpiceCatalog.preparations().containsKey(selection.id().toString())) return false;
                aggregated.merge(selection.id(), selection.count(), Math::addExact);
                if (aggregated.get(selection.id()) > 64) return false;
            }
            if (aggregated.size() > 6) return false;
            ghost = aggregated.entrySet().stream().map(e -> new Selection(e.getKey(), e.getValue())).toList();
            setChanged(); return true;
        } catch (RuntimeException invalid) { return false; }
    }
    public boolean setGhostFromHand(int index, ItemStack stack) {
        if (saucer || index < 0 || index >= 6 || corrupt != null) return false;
        List<Selection> chosen = new ArrayList<>(ghost);
        while (chosen.size() <= index) chosen.add(null);
        if (stack.isEmpty()) chosen.set(index, null);
        else {
            if (!KettleBlockEntity.ingredient(stack)) return false;
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
            chosen.set(index, new Selection(id, Math.min(64, stack.getCount())));
        }
        chosen.removeIf(java.util.Objects::isNull);
        boolean updated = configure(chosen);
        if (updated) sendData();
        return updated;
    }
    public boolean setSetting(int value) {
        if (!saucer || value < 1 || value > 5 || job != null) return false;
        setting = value; setChanged(); sendData(); return true;
    }
    private boolean powered() { return !isOverStressed() && Math.abs(getSpeed()) >= 16; }
    private int workPerTick() { return Math.min((int) Math.abs(getSpeed()), 256); }
    private int accrueWork() {
        int work = workPerTick();
        if (work == 0) return 0;
        int total = workRemainder + work;
        workRemainder = total % 32;
        setChanged(); // A fractional-only tick changes the persisted remainder too.
        return total / 32;
    }
    private boolean selectedForSlot(int slot, ItemStack stack) {
        if (slot < 0 || slot >= ghost.size() || stack.isEmpty() || stack.hasTag()) return false;
        return ghost.get(slot).id().equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }
    private boolean canOutput(int slot, ItemStack value) {
        ItemStack current = inventory.getStackInSlot(slot);
        return current.isEmpty() || ItemStack.isSameItemSameTags(current, value)
                && current.getCount() <= Math.min(current.getMaxStackSize(), inventory.getSlotLimit(slot)) - value.getCount();
    }
    private void output(int slot, ItemStack value) {
        ItemStack current = inventory.getStackInSlot(slot).copy();
        if (current.isEmpty()) inventory.setStackInSlot(slot, value.copy());
        else { current.grow(value.getCount()); inventory.setStackInSlot(slot, current); }
    }
    @Override public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;
        if (corrupt != null) waiting = "invalid_data";
        else if (saucer) tickSaucer(); else tickMaker();
        int stage = corrupt != null ? 2 : "working".equals(waiting) ? 1
                : "ready".equals(waiting) ? 3 : waitingCode() == 13 ? 0 : 2;
        if (getBlockState().getValue(SauceMachineBlock.STAGE) != stage)
            level.setBlock(worldPosition, getBlockState().setValue(SauceMachineBlock.STAGE, stage), 2);
    }
    private void tickMaker() {
        if (batch == null) {
            if (level.hasNeighborSignal(worldPosition)) { waiting = "redstone"; return; }
            if (!startMaker()) return;
        }
        if (!batch.finished()) {
            if (!KettleBlockEntity.heated(level, worldPosition)) { waiting = "no_heat"; return; }
            if (!powered()) { waiting = isOverStressed() ? "overstressed" : "no_rotation"; return; }
            int progress = accrueWork();
            if (progress > 0) batch = batch.advance(progress);
            waiting = "working";
        }
        if (batch.finished()) {
            ItemStack products = batch.products();
            if (!canOutput(7, products)) { waiting = "blocked_output"; return; }
            output(7, products); batch = null; workRemainder = 0; waiting = "ready"; setChanged();
        }
    }
    private boolean startMaker() {
        if (ghost.isEmpty()) { waiting = "missing_ingredients"; return false; }
        if (water.getFluidAmount() != 1000 || water.getFluid().getFluid() != Fluids.WATER || water.getFluid().hasTag()) {
            waiting = "missing_water"; return false;
        }
        if (inventory.getStackInSlot(6).getCount() < 4 || !inventory.isItemValid(6, inventory.getStackInSlot(6))) {
            waiting = "missing_bottles"; return false;
        }
        List<ItemStack> escrow = new ArrayList<>();
        List<KettleBatch.SlotInput> equivalents = new ArrayList<>();
        var preparations = SpiceCatalog.preparations();
        if (ghost.stream().anyMatch(selection -> !preparations.containsKey(selection.id().toString()))) {
            waiting = "invalid_ingredients"; return false;
        }
        int[] counts = new int[6];
        for (int slot = 0; slot < 6; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            ResourceLocation id = stack.isEmpty() ? null : ForgeRegistries.ITEMS.getKey(stack.getItem());
            int required = 0;
            if (id != null) for (Selection selection : ghost) if (selection.id().equals(id)) required += selection.count();
            if (!stack.isEmpty() && (stack.hasTag() || !preparations.containsKey(id == null ? "" : id.toString()) || required == 0)) {
                waiting = "invalid_ingredients"; return false;
            }
            int already = 0;
            for (int previous = 0; previous < slot; previous++) if (id != null && id.equals(ForgeRegistries.ITEMS.getKey(inventory.getStackInSlot(previous).getItem())))
                already += counts[previous];
            counts[slot] = Math.min(stack.getCount(), Math.max(0, required-already));
            escrow.add(stack.copyWithCount(counts[slot]));
            var equivalent = id == null ? null : preparations.get(id.toString());
            equivalents.add(counts[slot] == 0 ? new KettleBatch.SlotInput("!empty", 1, 0)
                    : new KettleBatch.SlotInput(equivalent.rootId(), equivalent.rootEquivalents(), counts[slot]));
        }
        for (Selection selection : ghost) {
            int paid = 0;
            for (int i = 0; i < 6; i++) if (selection.id().equals(ForgeRegistries.ITEMS.getKey(inventory.getStackInSlot(i).getItem()))) paid += counts[i];
            if (paid != selection.count()) { waiting = "missing_ingredients"; return false; }
        }
        SauceComposition composition;
        try { composition = SauceComposition.of(equivalents, java.util.Arrays.stream(counts).boxed().toList(), SpiceCatalog.roots()); }
        catch (RuntimeException invalid) { waiting = "invalid_data"; return false; }
        if (!canOutput(7, SauceBottleItem.full(composition, 4))) { waiting = "blocked_output"; return false; }
        ReservedSauceBatch paid = new ReservedSauceBatch(escrow, new ItemStack(Items.GLASS_BOTTLE, 4), 1000, composition, equivalents, 0, false);
        for (int i = 0; i < 6; i++) if (counts[i] > 0) {
            ItemStack remaining = inventory.getStackInSlot(i).copy(); remaining.shrink(counts[i]); inventory.setStackInSlot(i, remaining);
        }
        ItemStack bottles = inventory.getStackInSlot(6).copy(); bottles.shrink(4); inventory.setStackInSlot(6, bottles);
        water.drain(1000, IFluidHandler.FluidAction.EXECUTE);
        batch = paid; workRemainder = 0; setChanged(); return true;
    }
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level == null || level.isClientSide) return InteractionResult.SUCCESS;
        if (corrupt != null) { player.displayClientMessage(Component.literal("Invalid saved sauce machine state; processing disabled"), true); return InteractionResult.CONSUME; }
        ItemStack held = player.getItemInHand(hand);
        if (!saucer && held.is(Items.WATER_BUCKET) && water.isEmpty()) {
            boolean creative = player.getAbilities().instabuild;
            ItemStack returned = new ItemStack(Items.BUCKET);
            if ((creative || canOutput(8, returned))
                    && water.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 1000) {
                if (!creative) { held.shrink(1); output(8, returned); }
                return InteractionResult.CONSUME;
            }
        }
        if (saucer && held.isEmpty() && player.isShiftKeyDown() && job == null && !inventory.getStackInSlot(2).isEmpty()) {
            ItemStack active = inventory.getStackInSlot(2).copy(); inventory.setStackInSlot(2, ItemStack.EMPTY);
            player.setItemInHand(hand, active); return InteractionResult.CONSUME;
        }
        if (player instanceof ServerPlayer server) NetworkHooks.openScreen(server, this, worldPosition);
        return InteractionResult.CONSUME;
    }
    @Override public Component getDisplayName() { return Component.translatable("block.spices_and_seasoning."
            + (saucer ? "saucer" : "automatic_sauce_maker")); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new SauceMachineMenu(id, inv, this, data);
    }
    public boolean busySaucer() { return job != null; }
    public boolean invalidState() { return corrupt != null; }
    boolean hasRecoveryDrop() { return invalidState() || recoveryDropped; }
    public void dropContents() {
        if (level == null || level.isClientSide) return;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, worldPosition, stack.copy());
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
        if (batch != null) {
            if (batch.finished()) net.minecraft.world.level.block.Block.popResource(level, worldPosition, batch.products());
            else {
                for (ItemStack stack : batch.ingredients()) if (!stack.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, worldPosition, stack);
                net.minecraft.world.level.block.Block.popResource(level, worldPosition, batch.bottles());
                net.minecraft.world.level.block.Block.popResource(level, worldPosition, RecoveryFlaskItem.containing(1000));
            }
            batch = null;
        }
        if (job != null) { job.salvage(level, worldPosition); job = null; }
        if (!water.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, worldPosition, RecoveryFlaskItem.containing(water.getFluidAmount()));
        water.drain(1000, IFluidHandler.FluidAction.EXECUTE);
        if (corrupt != null) {
            ItemStack recovery = new ItemStack(saucer ? SauceMachineContent.SAUCER_ITEM.get() : SauceMachineContent.MAKER_ITEM.get());
            recovery.getOrCreateTagElement("BlockEntityTag").put("Corrupt", corrupt.copy());
            net.minecraft.world.level.block.Block.popResource(level, worldPosition, recovery);
            recoveryDropped = true; corrupt = null;
        }
    }
    @Override protected void write(CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.put("Inventory", inventory.serializeNBT());
        if (!saucer) {
            tag.put("Water", water.writeToNBT(new CompoundTag()));
            ListTag entries = new ListTag();
            for (Selection selection : ghost) {
                CompoundTag entry = new CompoundTag(); entry.putString("id", selection.id().toString()); entry.putInt("count", selection.count()); entries.add(entry);
            }
            tag.put("Ghost", entries);
            if (batch != null) tag.put("Batch", batch.save());
        } else {
            tag.putInt("Setting", setting);
            if (job != null) tag.put("Job", job.save());
        }
        tag.putInt("WorkRemainder", workRemainder);
        if (corrupt != null) tag.put("Corrupt", corrupt.copy());
    }
    @Override protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        batch = null; job = null; ghost = List.of(); setting = 1;
        corrupt = MachineSavedInputs.opaque(tag.get("Corrupt"));
        // Already issued recovery items used JobOrBatch. Never decode that field as live escrow.
        if (corrupt == null) corrupt = MachineSavedInputs.opaque(tag.get("JobOrBatch"));
        else quarantine(tag, "JobOrBatch");
        if (!inventory.loadSaved(tag.get("Inventory"), this::validSavedItem)) quarantine(tag, "Inventory");
        Tag rawWater = tag.get("Water");
        if (!MachineSavedInputs.loadWater(water, saucer ? null : rawWater) || saucer && rawWater != null)
            quarantine(tag, "Water");
        int savedWork = tag.getInt("WorkRemainder");
        workRemainder = 0;
        if (tag.contains("WorkRemainder", Tag.TAG_INT) && savedWork >= 0 && savedWork < 32) workRemainder = savedWork;
        else quarantine(tag, "WorkRemainder");
        if (saucer) {
            int savedSetting = tag.getInt("Setting");
            if (tag.contains("Setting", Tag.TAG_INT) && savedSetting >= 1 && savedSetting <= 5) setting = savedSetting;
            else quarantine(tag, "Setting");
            if (tag.get("Job") instanceof CompoundTag raw) job = SaucerJob.read(raw).orElse(null);
            if (job == null) quarantine(tag, "Job");
            quarantine(tag, "Batch");
        } else {
            Tag rawGhost = tag.get("Ghost");
            if (!MachineSavedInputs.optionalCompoundList(rawGhost, 6) || rawGhost != null && !loadGhost((ListTag) rawGhost))
                quarantine(tag, "Ghost");
            if (tag.get("Batch") instanceof CompoundTag raw) batch = ReservedSauceBatch.read(raw).orElse(null);
            if (batch == null) quarantine(tag, "Batch");
            quarantine(tag, "Job");
        }
    }
    private void quarantine(CompoundTag tag, String key) {
        corrupt = MachineSavedInputs.preserve(corrupt, key, tag.get(key));
    }
    private boolean loadGhost(ListTag entries) {
        List<Selection> read = new ArrayList<>();
        for (Tag value : entries) {
            if (!(value instanceof CompoundTag entry) || !entry.getAllKeys().equals(Set.of("id", "count"))
                    || !entry.contains("id", Tag.TAG_STRING) || !entry.contains("count", Tag.TAG_INT)) return false;
            ResourceLocation id = ResourceLocation.tryParse(entry.getString("id"));
            int count = entry.getInt("count");
            // A stale future recipe is editable, not corruption of an already paid batch.
            if (id == null || count < 1 || count > 64
                    || read.stream().anyMatch(selection -> selection.id().equals(id))) return false;
            read.add(new Selection(id, count));
        }
        ghost = List.copyOf(read);
        return true;
    }
    private boolean validSavedItem(int slot, ItemStack stack) {
        if (!saucer) return switch (slot) {
            case 7 -> SauceBottleItem.read(stack).filter(value -> value.remainingDoses() == 5).isPresent();
            case 8 -> stack.is(Items.BUCKET) && !stack.hasTag();
            default -> inventory.isItemValid(slot, stack);
        };
        return switch (slot) {
            case 0, 1 -> inventory.isItemValid(slot, stack);
            case 2 -> stack.getCount() == 1 && SauceBottleItem.read(stack).filter(value -> value.remainingDoses() < 5).isPresent();
            case 3 -> saucerFood(stack)
                    && SeasoningNbt.read(stack).filter(value -> value.totalMb() > 0).isPresent();
            case 4 -> stack.is(Items.GLASS_BOTTLE) && !stack.hasTag();
            default -> false;
        };
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (side != null && capability == ForgeCapabilities.ITEM_HANDLER)
            return (side == Direction.UP ? top : side == Direction.DOWN ? bottom : this.side).cast();
        if (!saucer && side != null && side.getAxis().isHorizontal() && capability == ForgeCapabilities.FLUID_HANDLER)
            return fluid.cast();
        return super.getCapability(capability, side);
    }
    @Override public void invalidateCaps() { super.invalidateCaps(); top.invalidate(); side.invalidate(); bottom.invalidate(); fluid.invalidate(); }
    @Override public void reviveCaps() {
        super.reviveCaps();
        top = LazyOptional.of(() -> new Port(Direction.UP)); side = LazyOptional.of(() -> new Port(Direction.NORTH));
        bottom = LazyOptional.of(() -> new Port(Direction.DOWN)); fluid = LazyOptional.of(() -> new WaterPort());
    }
    private final class Port implements IItemHandler {
        private final Direction face;
        Port(Direction face) { this.face = face; }
        private int[] slots() {
            if (saucer) return face == Direction.UP ? new int[]{0} : face == Direction.DOWN ? new int[]{3,4} : new int[]{1};
            return face == Direction.UP ? new int[]{0,1,2,3,4,5} : face == Direction.DOWN ? new int[]{7,8} : new int[]{6};
        }
        @Override public int getSlots() { return slots().length; }
        private int actual(int slot) { int[] available = slots(); return slot >= 0 && slot < available.length ? available[slot] : -1; }
        @Override public ItemStack getStackInSlot(int slot) { int actual = actual(slot); return actual < 0 ? ItemStack.EMPTY : inventory.getStackInSlot(actual).copy(); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            int actual = actual(slot);
            return actual < 0 || face == Direction.DOWN || corrupt != null
                    || !saucer && face == Direction.UP && !selectedForSlot(actual, stack)
                    ? stack : inventory.insertItem(actual, stack, simulate);
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            int actual = actual(slot);
            return actual < 0 || face != Direction.DOWN || corrupt != null ? ItemStack.EMPTY : inventory.extractItem(actual, amount, simulate);
        }
        @Override public int getSlotLimit(int slot) { int actual = actual(slot); return actual < 0 ? 0 : inventory.getSlotLimit(actual); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            int actual = actual(slot);
            return actual >= 0 && face != Direction.DOWN && inventory.isItemValid(actual, stack)
                    && (saucer || face != Direction.UP || selectedForSlot(actual, stack));
        }
    }
    private final class WaterPort implements IFluidHandler {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return tank == 0 ? water.getFluid().copy() : FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return tank == 0 ? 1000 : 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return tank == 0 && water.isFluidValid(stack); }
        @Override public int fill(FluidStack stack, FluidAction action) { return corrupt != null ? 0 : water.fill(stack, action); }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
    }
    private void tickSaucer() {
        if (job == null) {
            if (level.hasNeighborSignal(worldPosition)) { waiting = "redstone"; return; }
            if (!startSaucer()) return;
        }
        if (job.progress() < job.doses() * 20) {
            if (!powered()) { waiting = isOverStressed() ? "overstressed" : "no_rotation"; return; }
            int progress = accrueWork();
            if (progress > 0) job = job.advance(progress);
            waiting = "working";
        }
        if (job.progress() == job.doses() * 20) {
            var result = job.result();
            if (result.isEmpty()) {
                waiting = "invalid_data";
                corrupt = MachineSavedInputs.preserve(corrupt, "Job", job.save());
                job = null; workRemainder = 0; setChanged();
                return;
            }
            ItemStack active = job.partial();
            ItemStack empty = new ItemStack(Items.GLASS_BOTTLE, job.emptyCount());
            if (!canOutput(3, result.get()) || !active.isEmpty() && !inventory.getStackInSlot(2).isEmpty()
                    || !empty.isEmpty() && !canOutput(4, empty)) { waiting = "blocked_output"; return; }
            output(3, result.get());
            if (!active.isEmpty()) inventory.setStackInSlot(2, active);
            if (!empty.isEmpty()) output(4, empty);
            job = null; workRemainder = 0; waiting = "ready"; setChanged();
        }
    }
    private boolean startSaucer() {
        ItemStack food = inventory.getStackInSlot(0);
        if (food.isEmpty()) { waiting = "missing_food"; return false; }
        if (!saucerFood(food)) { waiting = "invalid_data"; return false; }
        var old = SeasoningNbt.read(food);
        if (old.isEmpty()) { waiting = "invalid_data"; return false; }
        if (old.get().totalMb() + setting * SeasoningDose.DOSE_MB > SeasoningDose.MAX_MB) {
            waiting = "full_seasoning"; return false;
        }
        List<ItemStack> paid = new ArrayList<>();
        ItemStack active = inventory.getStackInSlot(2);
        ItemStack supply = inventory.getStackInSlot(1);
        int remaining = setting;
        SauceComposition composition = null;
        if (!active.isEmpty()) {
            var value = SauceBottleItem.read(active);
            if (value.isEmpty() || active.getCount() != 1) { waiting = "invalid_data"; return false; }
            paid.add(active.copyWithCount(1)); composition = value.get().composition();
            remaining -= Math.min(remaining, value.get().remainingDoses());
        }
        if (remaining > 0) {
            var value = SauceBottleItem.read(supply);
            if (value.isEmpty()) { waiting = "missing_bottles"; return false; }
            if (composition != null && !composition.equals(value.get().composition())) {
                waiting = "different_sauce"; return false;
            }
            composition = value.get().composition();
            int count = (remaining + value.get().remainingDoses() - 1) / value.get().remainingDoses();
            if (count > supply.getCount() || paid.size() + count > 5) { waiting = "missing_bottles"; return false; }
            for (int i = 0; i < count; i++) paid.add(supply.copyWithCount(1));
        }
        if (composition == null) { waiting = "missing_bottles"; return false; }
        try {
            var result = old.get();
            for (int i = 0; i < setting; i++) result = result.add(composition, 50);
        } catch (RuntimeException invalid) { waiting = "invalid_data"; return false; }
        SaucerJob candidate = new SaucerJob(food.copyWithCount(1), composition, setting, paid, 0);
        var output = candidate.result();
        if (output.isEmpty()) { waiting = "invalid_data"; return false; }
        ItemStack glass = new ItemStack(Items.GLASS_BOTTLE, candidate.emptyCount());
        if (!canOutput(3, output.get()) || !glass.isEmpty() && !canOutput(4, glass)) {
            waiting = "blocked_output"; return false;
        }
        // All physical inputs move into saved escrow before a single tick of work.
        ItemStack foods = food.copy(); foods.shrink(1); inventory.setStackInSlot(0, foods);
        if (!active.isEmpty()) inventory.setStackInSlot(2, ItemStack.EMPTY);
        int supplied = paid.size() - (active.isEmpty() ? 0 : 1);
        if (supplied > 0) {
            ItemStack bottles = supply.copy(); bottles.shrink(supplied); inventory.setStackInSlot(1, bottles);
        }
        job = candidate; workRemainder = 0; setChanged(); return true;
    }
    private record SaucerJob(ItemStack food, SauceComposition sauce, int doses, List<ItemStack> bottles, int progress) {
        SaucerJob {
            if (food == null || !saucerFood(food) || food.getCount() != 1 || sauce == null || doses < 1 || doses > 5
                    || bottles == null || bottles.isEmpty() || bottles.size() > 5 || progress < 0 || progress > doses * 20)
                throw new IllegalArgumentException("Invalid saved saucer job");
            List<ItemStack> copies = new ArrayList<>();
            int capacity = 0;
            for (ItemStack bottle : bottles) {
                var contents = SauceBottleItem.read(bottle);
                if (bottle.getCount() != 1 || contents.isEmpty() || !contents.get().composition().equals(sauce))
                    throw new IllegalArgumentException("Mixed or malformed paid bottle");
                capacity += contents.get().remainingDoses(); copies.add(bottle.copy());
            }
            if (capacity < doses || capacity - SauceBottleItem.read(bottles.get(bottles.size()-1)).orElseThrow().remainingDoses() >= doses)
                throw new IllegalArgumentException("Nonminimal paid bottles");
            bottles = List.copyOf(copies); food = food.copy();
        }
        @Override public ItemStack food() { return food.copy(); }
        @Override public List<ItemStack> bottles() { return bottles.stream().map(ItemStack::copy).toList(); }
        SaucerJob advance(int delta) { return new SaucerJob(food, sauce, doses, bottles, Math.min(doses*20, progress+delta)); }
        java.util.Optional<ItemStack> result() {
            var old = SeasoningNbt.read(food);
            if (old.isEmpty() || old.get().totalMb() + doses * 50 > 250) return java.util.Optional.empty();
            try {
                var value = old.get();
                for (int i = 0; i < doses; i++) value = value.add(sauce, 50);
                ItemStack result = food.copy(); SeasoningNbt.write(result, value);
                return java.util.Optional.of(result);
            } catch (RuntimeException invalid) { return java.util.Optional.empty(); }
        }
        int emptyCount() {
            int remaining = doses, empty = 0;
            for (ItemStack bottle : bottles) {
                int available = SauceBottleItem.read(bottle).orElseThrow().remainingDoses();
                int spent = Math.min(remaining, available); remaining -= spent;
                if (spent == available) empty++;
            }
            return empty;
        }
        ItemStack partial() {
            int remaining = doses;
            for (ItemStack bottle : bottles) {
                int available = SauceBottleItem.read(bottle).orElseThrow().remainingDoses();
                int spent = Math.min(remaining, available); remaining -= spent;
                if (spent < available) return SauceBottleItem.afterSplash(bottle, spent).orElseThrow();
            }
            return ItemStack.EMPTY;
        }
        CompoundTag save() {
            CompoundTag tag = new CompoundTag(); tag.putInt("v", 1); tag.put("food", food.save(new CompoundTag()));
            tag.put("sauce", sauce.save()); tag.putInt("doses", doses); tag.putInt("progress", progress);
            ListTag list = new ListTag(); for (ItemStack stack : bottles) list.add(stack.save(new CompoundTag()));
            tag.put("bottles", list); return tag;
        }
        static java.util.Optional<SaucerJob> read(CompoundTag tag) {
            if (!tag.getAllKeys().equals(Set.of("v", "food", "sauce", "doses", "progress", "bottles"))
                    || !tag.contains("v", Tag.TAG_INT) || tag.getInt("v") != 1
                    || !tag.contains("food", Tag.TAG_COMPOUND) || !tag.contains("sauce", Tag.TAG_COMPOUND)
                    || !tag.contains("doses", Tag.TAG_INT) || !tag.contains("progress", Tag.TAG_INT)
                    || !tag.contains("bottles", Tag.TAG_LIST)) return java.util.Optional.empty();
            var sauce = SauceComposition.read(tag.getCompound("sauce"));
            if (sauce.isEmpty()) return java.util.Optional.empty();
            try {
                List<ItemStack> bottles = new ArrayList<>();
                for (Tag raw : tag.getList("bottles", Tag.TAG_COMPOUND)) bottles.add(ItemStack.of((CompoundTag) raw));
                var restored = new SaucerJob(ItemStack.of(tag.getCompound("food")), sauce.get(),
                        tag.getInt("doses"), bottles, tag.getInt("progress"));
                return restored.result().isPresent() ? java.util.Optional.of(restored) : java.util.Optional.empty();
            } catch (RuntimeException invalid) { return java.util.Optional.empty(); }
        }
        void salvage(net.minecraft.world.level.Level level, BlockPos pos) {
            // No seasoning is paid until commit. Breaking unfinished job returns original food/bottles.
            if (progress == doses * 20 && result().isPresent()) {
                net.minecraft.world.level.block.Block.popResource(level, pos, result().orElseThrow());
                if (emptyCount() > 0) net.minecraft.world.level.block.Block.popResource(level, pos,
                        new ItemStack(Items.GLASS_BOTTLE, emptyCount()));
                if (!partial().isEmpty()) net.minecraft.world.level.block.Block.popResource(level, pos, partial());
            } else {
                net.minecraft.world.level.block.Block.popResource(level, pos, food.copy());
                for (ItemStack stack : bottles) net.minecraft.world.level.block.Block.popResource(level, pos, stack.copy());
            }
        }
    }
}
