package com.bettercontent.betterspicyfarmers.seasoning.mixin;

import com.bettercontent.betterspicyfarmers.api.SpiceApi;
import com.bettercontent.betterspicyfarmers.seasoning.PlacedFoodAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vectorwing.farmersdelight.common.block.PieBlock;

@Mixin(value=PieBlock.class,remap=false)
public abstract class PieMixin {
    @Shadow(remap=false) protected abstract InteractionResult consumeBite(Level level,BlockPos pos,BlockState state,Player player);
    @Shadow(remap=false) protected abstract InteractionResult cutSlice(Level level,BlockPos pos,BlockState state,Player player,Item knife);
    @Redirect(method="use(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",at=@At(value="INVOKE",target="Lvectorwing/farmersdelight/common/block/PieBlock;consumeBite(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/InteractionResult;",remap=false),remap=true)
    private InteractionResult spicy$completedScope(PieBlock pie,Level level,BlockPos pos,BlockState state,Player player) {
        ItemStack serving=PlacedFoodAdapters.preview(level,pos,state,pie.getPieSliceItem());
        return com.bettercontent.betterspicyfarmers.seasoning.ServingContext.call(serving,1,() -> consumeBite(level,pos,state,player));
    }
    @Redirect(method="consumeBite",at=@At(value="INVOKE",target="Lvectorwing/farmersdelight/common/block/PieBlock;getPieSliceItem()Lnet/minecraft/world/item/ItemStack;"),remap=false)
    private ItemStack spicy$eatSlice(PieBlock pie,Level level,BlockPos pos,BlockState state,Player player) {
        return PlacedFoodAdapters.preview(level,pos,state,pie.getPieSliceItem());
    }
    @Redirect(method="use(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",at=@At(value="INVOKE",target="Lvectorwing/farmersdelight/common/block/PieBlock;cutSlice(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/Item;)Lnet/minecraft/world/InteractionResult;",remap=false),remap=true)
    private InteractionResult spicy$cutScope(PieBlock pie,Level level,BlockPos pos,BlockState state,Player player,Item knife) {
        // Native FD removes the final pie BEFORE requesting its dropped slice. Capture
        // the paid portion while the ledger still exists; always unwind the scope.
        ItemStack serving=PlacedFoodAdapters.preview(level,pos,state,pie.getPieSliceItem());
        return com.bettercontent.betterspicyfarmers.seasoning.ServingContext.call(serving,1,() -> cutSlice(level,pos,state,player,knife));
    }
    @Redirect(method="cutSlice",at=@At(value="INVOKE",target="Lvectorwing/farmersdelight/common/block/PieBlock;getPieSliceItem()Lnet/minecraft/world/item/ItemStack;"),remap=false)
    private ItemStack spicy$cutSlice(PieBlock pie,Level level,BlockPos pos,BlockState state,Player player,Item knife) {
        return com.bettercontent.betterspicyfarmers.seasoning.ServingContext.currentOr(PlacedFoodAdapters.preview(level,pos,state,pie.getPieSliceItem()));
    }
    @Redirect(method="consumeBite",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;canEat(Z)Z",remap=true),remap=false)
    private boolean spicy$allowBite(Player player,boolean always,Level level,BlockPos pos,BlockState state,Player ignored) {
        ItemStack serving=PlacedFoodAdapters.preview(level,pos,state,((PieBlock)(Object)this).getPieSliceItem());
        return player.canEat(always) || player.getFoodData().getSaturationLevel()<player.getFoodData().getFoodLevel() || SpiceApi.isSpicy(player,serving);
    }
    @Inject(method="consumeBite",at=@At("RETURN"),remap=false)
    private void spicy$ate(Level level,BlockPos pos,BlockState state,Player player,CallbackInfoReturnable<InteractionResult> cir) {
        if(cir.getReturnValue().consumesAction()) PlacedFoodAdapters.completed(level,pos,state);
    }
    @Inject(method="cutSlice",at=@At("RETURN"),remap=false)
    private void spicy$cut(Level level,BlockPos pos,BlockState state,Player player,Item knife,CallbackInfoReturnable<InteractionResult> cir) {
        if(cir.getReturnValue().consumesAction()) PlacedFoodAdapters.completed(level,pos,state);
    }
}
