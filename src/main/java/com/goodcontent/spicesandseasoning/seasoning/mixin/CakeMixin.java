package com.goodcontent.spicesandseasoning.seasoning.mixin;

import com.goodcontent.spicesandseasoning.api.SpiceApi;
import com.goodcontent.spicesandseasoning.seasoning.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.ForgeEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(CakeBlock.class)
public abstract class CakeMixin {
    private static ItemStack spicy$serving(LevelAccessor access,BlockPos pos,BlockState state) {
        ItemStack cake=new ItemStack(Items.CAKE);
        return access instanceof Level level ? PlacedFoodAdapters.preview(level,pos,state,cake) : cake;
    }
    @Redirect(method="eat",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;canEat(Z)Z"))
    private static boolean spicy$allow(Player player,boolean always,LevelAccessor access,BlockPos pos,BlockState state,Player ignored) {
        if (player.canEat(always) || com.goodcontent.spicesandseasoning.core.SpiceMath.saturationRoom(
                player.getFoodData().getFoodLevel(),player.getFoodData().getSaturationLevel())) return true;
        if (access instanceof Level client && client.isClientSide
                && CakePrediction.clientNextIsSpicy(client,pos,client.getBlockState(pos))) return true;
        return SpiceApi.isSpicy(player,spicy$serving(access,pos,state));
    }
    @Redirect(method="eat",at=@At(value="INVOKE",target="Lnet/minecraft/world/food/FoodData;eat(IF)V"))
    private static void spicy$eat(FoodData data,int nutrition,float saturation,LevelAccessor access,BlockPos pos,BlockState state,Player player) {
        ItemStack serving=spicy$serving(access,pos,state);
        ServingContext.run(serving,1D/7D,() -> {
            data.eat(nutrition,saturation);
            // Vanilla cake lacks Finish. Emit it once, not a second direct HP/Diet award.
            if(access instanceof Level level && !level.isClientSide)
                ForgeEventFactory.onItemUseFinish(player,serving,0,ItemStack.EMPTY);
        });
    }
    @Redirect(method="eat",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/LevelAccessor;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private static boolean spicy$commit(LevelAccessor access,BlockPos pos,BlockState next,int flags) {
        return PlacedFoodAdapters.setCakeBite(access,pos,next,flags);
    }
}
