package com.bettercontent.betterspicyfarmers.integration.diet.mixin;

import com.bettercontent.betterspicyfarmers.integration.diet.DietIntegration;

import com.bettercontent.betterspicyfarmers.api.SpiceApi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/** Only relaxes Diet's redundant hunger-delta guard for a real positive-Spice serving.
 * Native active check, ConsumeItemStack cancellation, result application and sync stay intact.
 */
@Pseudo
@Mixin(targets="com.illusivesoulworks.diet.common.capability.PlayerDietTracker",remap=false)
public abstract class DietTrackerMixin {
    @ModifyArg(method={"consume(Lnet/minecraft/world/item/ItemStack;)V","consume(Lnet/minecraft/world/item/ItemStack;IF)V","consume(Ljava/util/List;IF)V"},
            at=@At(value="INVOKE",target="Lcom/illusivesoulworks/diet/common/capability/PlayerDietTracker;apply(Lcom/illusivesoulworks/diet/api/type/IDietResult;)V"),index=0,remap=false)
    private com.illusivesoulworks.diet.api.type.IDietResult spicy$once(com.illusivesoulworks.diet.api.type.IDietResult result) {
        return DietIntegration.once(result);
    }
    @Shadow(remap=false) private Player player;
    @Shadow(remap=false) private int prevFood;
    @Unique private int spicy$guard(FoodData food,ItemStack stack) {
        int actual=food.getFoodLevel();
        return actual==prevFood && !player.isCreative() && !player.isSpectator() && SpiceApi.isSpicy(player,com.bettercontent.betterspicyfarmers.seasoning.ServingContext.currentOr(stack))
                ? actual+1 : actual;
    }
    @Redirect(method="consume(Ljava/util/List;IF)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/food/FoodData;getFoodLevel()I",remap=true),remap=false)
    private int spicy$fullComponents(FoodData food,java.util.List<ItemStack> stacks,int nutrition,float saturation) {
        int actual=food.getFoodLevel();
        return actual==prevFood && !player.isCreative() && !player.isSpectator() && stacks.stream().anyMatch(s -> SpiceApi.isSpicy(player,s)) ? actual+1 : actual;
    }
    @Redirect(method="consume(Lnet/minecraft/world/item/ItemStack;)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/food/FoodData;getFoodLevel()I",remap=true),remap=false)
    private int spicy$fullServing(FoodData food,ItemStack stack) { return spicy$guard(food,stack); }
    @Redirect(method="consume(Lnet/minecraft/world/item/ItemStack;IF)V",at=@At(value="INVOKE",target="Lnet/minecraft/world/food/FoodData;getFoodLevel()I",remap=true),remap=false)
    private int spicy$fullExplicitServing(FoodData food,ItemStack stack,int nutrition,float saturation) { return spicy$guard(food,stack); }
}
