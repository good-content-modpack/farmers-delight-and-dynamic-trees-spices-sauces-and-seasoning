package com.bettercontent.betterspicyfarmers.seasoning.mixin;

import com.bettercontent.betterspicyfarmers.seasoning.PlacedFoodAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vectorwing.farmersdelight.common.block.FeastBlock;

@Mixin(value=FeastBlock.class,remap=false)
public abstract class FeastMixin {
    @Redirect(method="takeServing",at=@At(value="INVOKE",target="Lvectorwing/farmersdelight/common/block/FeastBlock;getServingItem(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/item/ItemStack;"),remap=false)
    private ItemStack spicy$extract(FeastBlock block,BlockState state,Level level,BlockPos pos,BlockState ignored,Player player,InteractionHand hand) {
        return PlacedFoodAdapters.preview(level,pos,state,block.getServingItem(state));
    }
    @Inject(method="takeServing",at=@At("RETURN"),remap=false)
    private void spicy$commit(Level level,BlockPos pos,BlockState state,Player player,InteractionHand hand,CallbackInfoReturnable<InteractionResult> cir) {
        if(cir.getReturnValue().consumesAction() && PlacedFoodAdapters.remaining(state)>0 &&
                PlacedFoodAdapters.remaining(level.getBlockState(pos))<PlacedFoodAdapters.remaining(state))
            PlacedFoodAdapters.completed(level,pos,state);
    }
}
