package com.bettercontent.betterspicyfarmers.seasoning.mixin;

import com.bettercontent.betterspicyfarmers.api.SpiceApi;
import com.bettercontent.betterspicyfarmers.seasoning.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.ForgeEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CakeBlock.class)
public abstract class CakeMixin {
    private static ItemStack spicy$serving(LevelAccessor access,BlockPos pos,BlockState state) {
        ItemStack cake=new ItemStack(Items.CAKE);
        return access instanceof Level level ? PlacedFoodAdapters.preview(level,pos,state,cake) : cake;
    }
    @Redirect(method="eat",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;canEat(Z)Z"))
    private static boolean spicy$allow(Player player,boolean always,LevelAccessor access,BlockPos pos,BlockState state,Player ignored) {
        return player.canEat(always) || player.getFoodData().getSaturationLevel()<player.getFoodData().getFoodLevel() ||
                SpiceApi.isSpicy(player,spicy$serving(access,pos,state));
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
    @Inject(method="eat",at=@At("RETURN"))
    private static void spicy$commit(LevelAccessor access,BlockPos pos,BlockState state,Player player,CallbackInfoReturnable<InteractionResult> cir) {
        if(access instanceof Level level && cir.getReturnValue().consumesAction()) PlacedFoodAdapters.completed(level,pos,state);
    }
}
