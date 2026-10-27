package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.api.SpiceCatalog;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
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
    public final FluidTank input = new FluidTank(1000, f -> f.getFluid() == Fluids.WATER) {
        @Override protected void onContentsChanged() { if (getFluidAmount() < 1000) progress = 0; setChanged(); }
    };
    public final FluidTank output = new FluidTank(1000, f -> SauceContent.id(f.getFluid()) != null) {
        @Override protected void onContentsChanged() { setChanged(); }
    };
    private int progress;
    private String active = "";
    private List<KettleBatch.SlotInput> cachedInputs;
    private Map<String,SpiceCatalog.IngredientEquivalent> cachedProfiles;
    private PreparedBatch cachedBatch;
    private boolean planningLimitExceeded;
    private static final org.slf4j.Logger LOGGER=com.mojang.logging.LogUtils.getLogger();
    public boolean planningLimitExceeded() { return planningLimitExceeded; }
    private LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> ingredients);
    private LazyOptional<IFluidHandler> inputCap = LazyOptional.of(() -> new Port(true));
    private LazyOptional<IFluidHandler> outputCap = LazyOptional.of(() -> new Port(false));
    public final ContainerData data = new ContainerData() {
        public int get(int i) { return switch(i) { case 0 -> progress; case 1 -> input.getFluidAmount(); case 2 -> output.getFluidAmount(); default -> 0; }; }
        public void set(int i,int value) { if(i==0) progress=value; }
        public int getCount() { return 3; }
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
    private record PreparedBatch(SpiceCatalog.SauceProfile profile,KettleBatch.Consumption consumption) {}
    private PreparedBatch recipe() {
        Map<String,SpiceCatalog.IngredientEquivalent> profiles=SpiceCatalog.preparations();
        List<KettleBatch.SlotInput> slots=slotInputs(profiles);
        if(profiles==cachedProfiles && slots.equals(cachedInputs)) return cachedBatch;
        // Checking six slots is bounded. Subset search runs only after inventory or
        // typed-profile changes, including mutation through a menu slot reference.
        cachedProfiles=profiles; cachedInputs=List.copyOf(slots); cachedBatch=null;
        planningLimitExceeded=false;
        var ordered=SpiceCatalog.sauces().values().stream()
            .sorted(Comparator.<SpiceCatalog.SauceProfile>comparingDouble(p -> -p.ingredientEquivalents().values().stream().mapToDouble(Double::doubleValue).sum()).thenComparing(SpiceCatalog.SauceProfile::id)).toList();
        try {
            for(var profile:ordered) {
                var consumption=KettleBatch.plan(slots,profile.ingredientEquivalents());
                if(consumption!=null) { cachedBatch=new PreparedBatch(profile,consumption); break; }
            }
        } catch(KettleBatch.PlanningLimitException excessive) {
            planningLimitExceeded=true;
            LOGGER.warn("Kettle at {} rejects ingredient composition: {}",worldPosition,excessive.getMessage());
        }
        return cachedBatch;
    }
    public static void tick(Level level, BlockPos pos, BlockState state, KettleBlockEntity kettle) {
        if(level.isClientSide) return;
        var batch=kettle.recipe();
        if(batch==null || kettle.input.getFluidAmount()!=1000) { kettle.progress=0; kettle.active=""; return; }
        var recipe=batch.profile();
        if(!recipe.id().equals(kettle.active)) { kettle.active=recipe.id(); kettle.progress=0; }
        BlockState heat=level.getBlockState(pos.below());
        boolean heated=heat.is(HEAT) && (!heat.hasProperty(BlockStateProperties.LIT) || heat.getValue(BlockStateProperties.LIT));
        int next=KettleBatch.advance(kettle.progress,heated,true);
        if(next!=kettle.progress) { kettle.progress=next; kettle.setChanged(); }
        if(kettle.progress<1200 || !KettleBatch.canCommit(kettle.input.getFluidAmount(),SauceContent.id(kettle.output.getFluid().getFluid()),kettle.output.getFluidAmount(),recipe.id())) return;
        // All eligibility is re-evaluated on this server tick. No callbacks external to
        // this entity run between preflight and commit; resources consume exactly once.
        FluidStack product=new FluidStack(SauceContent.fluid(recipe.id()),1000);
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
        public FluidStack getFluidInTank(int n) { return tank(n).getFluid().copy(); }
        public int getTankCapacity(int n) { return 1000; }
        public boolean isFluidValid(int n,FluidStack stack) { return !Boolean.FALSE.equals(inputOnly) && n==0 && input.isFluidValid(stack); }
        public int fill(FluidStack stack,FluidAction action) { return Boolean.FALSE.equals(inputOnly)?0:input.fill(stack,action); }
        public FluidStack drain(FluidStack stack,FluidAction action) { return Boolean.TRUE.equals(inputOnly)?FluidStack.EMPTY:output.drain(stack,action); }
        public FluidStack drain(int amount,FluidAction action) { return Boolean.TRUE.equals(inputOnly)?FluidStack.EMPTY:output.drain(amount,action); }
    }
}
