package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.sauce.SauceBottleItem;
import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.network.NetworkHooks;

public final class KettleBlock extends BaseEntityBlock {
    public KettleBlock(Properties properties) { super(properties); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new KettleBlockEntity(pos,state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        return level.isClientSide?null:createTickerHelper(type,KettleContent.ENTITY.get(),KettleBlockEntity::tick);
    }
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
        if(!(level.getBlockEntity(pos) instanceof KettleBlockEntity kettle)) return InteractionResult.PASS;
        if(level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack held=player.getItemInHand(hand);
        if(held.is(Items.GLASS_BOTTLE) && kettle.output.getFluidAmount()>=250) {
            var portion=kettle.output.drain(250,FluidAction.SIMULATE);
            if(portion.getAmount()==250 && SauceContent.valid(portion)) {
                ItemStack filled=SauceBottleItem.fromFluid(portion);
                var committed=kettle.output.drain(portion,FluidAction.EXECUTE);
                if(!committed.isFluidStackIdentical(portion)) throw new IllegalStateException("Kettle bottle preflight changed");
                replaceOne(player,hand,filled);
                return InteractionResult.CONSUME;
            }
        }
        if(held.is(Items.POTION) && PotionUtils.getPotion(held)==Potions.WATER && kettle.input.getSpace()>=250) {
            kettle.input.fill(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,250),FluidAction.EXECUTE);
            replaceOne(player,hand,new ItemStack(Items.GLASS_BOTTLE));
            return InteractionResult.CONSUME;
        }
        if(FluidUtil.interactWithFluidHandler(player,hand,kettle.manualPort())) return InteractionResult.CONSUME;
        if(player instanceof ServerPlayer server) NetworkHooks.openScreen(server,kettle,pos);
        return InteractionResult.CONSUME;
    }
    private static void replaceOne(Player player,InteractionHand hand,ItemStack result) {
        // Creative still consumes/replaces one vessel: no extractable free sauce.
        ItemStack held=player.getItemInHand(hand); held.shrink(1);
        if(held.isEmpty()) player.setItemInHand(hand,result);
        else if(!player.getInventory().add(result)) player.drop(result,false);
    }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState replacement,boolean moving) {
        if(!state.is(replacement.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof KettleBlockEntity kettle) {
            for(ItemStack stack:kettle.salvage()) popResource(level,pos,stack);
        }
        super.onRemove(state,level,pos,replacement,moving);
    }
}
