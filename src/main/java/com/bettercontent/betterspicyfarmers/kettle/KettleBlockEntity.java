package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import com.bettercontent.betterspicyfarmers.sauce.SauceComposition;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.*;
import net.minecraftforge.fluids.capability.*;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.*;
import net.minecraftforge.registries.ForgeRegistries;

public final class KettleBlockEntity extends BlockEntity implements MenuProvider {
    private static final TagKey<Block> HEAT = TagKey.create(Registries.BLOCK,new ResourceLocation("farmersdelight","heat_sources"));
    public final ItemStackHandler ingredients = new ItemStackHandler(6) {
        @Override protected void onContentsChanged(int slot) { progress = 0; setChanged(); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            ResourceLocation id=ForgeRegistries.ITEMS.getKey(stack.getItem());
            return id!=null && SpiceCatalog.preparations().containsKey(id.toString());
        }
    };
    public final FluidTank input = new FluidTank(1000, f -> f.getFluid() == Fluids.WATER && !f.hasTag()) {
        @Override protected void onContentsChanged() { if (getFluidAmount() < 1000) progress = 0; setChanged(); }
    };
    public final FluidTank output = new FluidTank(1000, SauceContent::valid) {
        @Override protected void onContentsChanged() { setChanged(); }
    };
    private int progress;
    private String active = "";
    private List<KettleBatch.SlotInput> cachedInputs;
    private Map<String,SpiceCatalog.IngredientEquivalent> cachedProfiles;
    private Map<String,Double> cachedPotencies;
    private PreparedBatch cachedBatch;
    private boolean planningLimitExceeded;
    private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
    public boolean planningLimitExceeded() { return planningLimitExceeded; }
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> ingredients);
    private LazyOptional<IFluidHandler> inputCap = LazyOptional.of(() -> new Port(true));
    private LazyOptional<IFluidHandler> outputCap = LazyOptional.of(() -> new Port(false));
    public final ContainerData data = new ContainerData() {
        public int get(int i) {
            PreparedBatch preview = i >= 3 ? recipe() : null;
            return switch(i) {
                case 0 -> progress; case 1 -> input.getFluidAmount(); case 2 -> output.getFluidAmount();
                case 3 -> preview == null ? 0 : preview.consumption().counts().stream().mapToInt(Integer::intValue).sum();
                case 4 -> preview == null ? 0 : (int)Math.min(32767,Math.round(preview.composition().unitsPerMb() * 50_000));
                default -> 0;
            };
        }
        public void set(int i,int value) { if(i==0) progress=value; }
        public int getCount() { return 5; }
    };
    public KettleBlockEntity(BlockPos pos, BlockState state) { super(KettleContent.ENTITY.get(),pos,state); }
    private List<KettleBatch.SlotInput> slotInputs(Map<String,SpiceCatalog.IngredientEquivalent> profiles) {
        List<KettleBatch.SlotInput> result=new ArrayList<>();
        for(int i=0;i<6;i++) {
            ItemStack stack=ingredients.getStackInSlot(i);
            if(stack.isEmpty()) { result.add(new KettleBatch.SlotInput("!empty",1,0)); continue; }
            ResourceLocation id=ForgeRegistries.ITEMS.getKey(stack.getItem());
            var profile=id==null?null:profiles.get(id.toString());
            if(profile==null || stack.getCount()>64) result.add(new KettleBatch.SlotInput("!invalid",1,1));
            else result.add(new KettleBatch.SlotInput(profile.rootId(),profile.rootEquivalents(),stack.getCount()));
        }
        return result;
    }
    private record PreparedBatch(KettleBatch.Consumption consumption,SauceComposition composition) {}
    private PreparedBatch recipe() {
        Map<String,SpiceCatalog.IngredientEquivalent> profiles=SpiceCatalog.preparations();
        List<KettleBatch.SlotInput> slots=slotInputs(profiles);
        Map<String,Double> potencies = SpiceCatalog.roots();
        if(profiles==cachedProfiles && potencies==cachedPotencies && slots.equals(cachedInputs)) return cachedBatch;
        // There is no preferred named-recipe subset. Every supplied, recognized item
        // belongs to this batch; a surplus of the same root is not left behind.
        cachedProfiles=profiles; cachedPotencies=potencies; cachedInputs=List.copyOf(slots); cachedBatch=null;
        planningLimitExceeded=false;
        if (slots.stream().noneMatch(s -> s.count()>0) ||
                slots.stream().filter(s -> s.count()>0).anyMatch(s -> !potencies.containsKey(s.root()))) return null;
        try {
            List<Integer> all=slots.stream().map(KettleBatch.SlotInput::count).toList();
            cachedBatch=new PreparedBatch(new KettleBatch.Consumption(all),SauceComposition.of(slots,all,potencies));
        } catch(IllegalArgumentException | ArithmeticException invalid) {
            LOGGER.warn("Kettle at {} rejects unrepresentable mixture: {}",worldPosition,invalid.getMessage());
        }
        return cachedBatch;
    }
    public static void tick(Level level, BlockPos pos, BlockState state, KettleBlockEntity kettle) {
        if(level.isClientSide) return;
        var batch=kettle.recipe();
        if(batch==null || kettle.input.getFluidAmount()!=1000) {
            if(kettle.progress!=0 || !kettle.active.isEmpty()) { kettle.progress=0; kettle.active=""; kettle.setChanged(); }
            return;
        }
        if(!batch.composition().identity().equals(kettle.active)) {
            kettle.active=batch.composition().identity(); kettle.progress=0; kettle.setChanged();
        }
        BlockState heat=level.getBlockState(pos.below());
        boolean heated=heat.is(HEAT) && (!heat.hasProperty(BlockStateProperties.LIT) || heat.getValue(BlockStateProperties.LIT));
        int next=KettleBatch.advance(kettle.progress,heated,true);
        if(next!=kettle.progress) { kettle.progress=next; kettle.setChanged(); }
        if(kettle.progress<1200 || kettle.input.getFluidAmount()!=1000 || !kettle.output.isEmpty()) return;
        // All eligibility is re-evaluated on this server tick. No callbacks external to
        // this entity run between preflight and commit; resources consume exactly once.
        // All newly produced batches use the tagged carrier: a named vanilla bucket
        // cannot retain production-time potency, even for a fixed named recipe.
        FluidStack product=SauceContent.mixed(batch.composition(),1000);
        if(kettle.output.fill(product,IFluidHandler.FluidAction.SIMULATE)!=1000) return;
        for(int slot=0;slot<6;slot++) {
            int count=batch.consumption().counts().get(slot);
            if(count>0) kettle.ingredients.extractItem(slot,count,false);
        }
        kettle.input.drain(1000,IFluidHandler.FluidAction.EXECUTE);
        kettle.output.fill(product,IFluidHandler.FluidAction.EXECUTE);
        kettle.progress=0; kettle.setChanged();
    }
    /** Called once by block replacement, not on chunk unload. Clear before spawning. */
    public List<ItemStack> salvage() {
        List<ItemStack> drops=new ArrayList<>();
        for(int i=0;i<6;i++) { ItemStack stack=ingredients.getStackInSlot(i); if(!stack.isEmpty()) drops.add(stack.copy()); ingredients.setStackInSlot(i,ItemStack.EMPTY); }
        if(!input.isEmpty()) drops.add(RecoveryFlaskItem.containing(input.drain(1000,IFluidHandler.FluidAction.EXECUTE)));
        if(!output.isEmpty()) drops.add(RecoveryFlaskItem.containing(output.drain(1000,IFluidHandler.FluidAction.EXECUTE)));
        return drops;
    }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag); tag.put("Ingredients",ingredients.serializeNBT()); tag.put("Input",input.writeToNBT(new CompoundTag())); tag.put("Output",output.writeToNBT(new CompoundTag())); tag.putInt("Progress",progress); tag.putString("Active",active);
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag); ingredients.deserializeNBT(tag.getCompound("Ingredients")); input.readFromNBT(tag.getCompound("Input")); output.readFromNBT(tag.getCompound("Output")); progress=Math.max(0,Math.min(1200,tag.getInt("Progress"))); active=tag.getString("Active");
    }
    @Override public Component getDisplayName() { return Component.translatable("container.better_spicy_farmers.kettle"); }
    @Override public AbstractContainerMenu createMenu(int id,Inventory inv,Player player) { return new KettleMenu(id,inv,this,data); }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side) {
        if(cap==ForgeCapabilities.ITEM_HANDLER) return itemCap.cast();
        if(cap==ForgeCapabilities.FLUID_HANDLER) return (side==Direction.DOWN?outputCap:inputCap).cast();
        return super.getCapability(cap,side);
    }
    @Override public void invalidateCaps() { super.invalidateCaps(); itemCap.invalidate(); inputCap.invalidate(); outputCap.invalidate(); }
    @Override public void reviveCaps() { super.reviveCaps(); itemCap=LazyOptional.of(() -> ingredients); inputCap=LazyOptional.of(() -> new Port(true)); outputCap=LazyOptional.of(() -> new Port(false)); }
    public IFluidHandler manualPort() { return new Port(null); }
    private final class Port implements IFluidHandler {
        private final Boolean inputOnly;
        Port(Boolean inputOnly) { this.inputOnly=inputOnly; }
        public int getTanks() { return inputOnly==null?2:1; }
        private FluidTank tank(int n) { return Boolean.FALSE.equals(inputOnly) || inputOnly==null && n==1?output:input; }
        public FluidStack getFluidInTank(int n) {
            FluidStack stack=tank(n).getFluid();
            return tank(n)==output && !stack.isEmpty() && !SauceContent.valid(stack) ? FluidStack.EMPTY : stack.copy();
        }
        public int getTankCapacity(int n) { return 1000; }
        public boolean isFluidValid(int n,FluidStack stack) { return !Boolean.FALSE.equals(inputOnly) && n==0 && input.isFluidValid(stack); }
        public int fill(FluidStack stack,FluidAction action) { return Boolean.FALSE.equals(inputOnly)?0:input.fill(stack,action); }
        public FluidStack drain(FluidStack stack,FluidAction action) {
            return Boolean.TRUE.equals(inputOnly) || !SauceContent.valid(output.getFluid()) ? FluidStack.EMPTY : output.drain(stack,action);
        }
        public FluidStack drain(int amount,FluidAction action) {
            return Boolean.TRUE.equals(inputOnly) || !SauceContent.valid(output.getFluid()) ? FluidStack.EMPTY : output.drain(amount,action);
        }
    }
}
