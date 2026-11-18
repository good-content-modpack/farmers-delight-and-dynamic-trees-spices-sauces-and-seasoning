package com.bettercontent.betterspicyfarmers.kettle;

import com.bettercontent.betterspicyfarmers.sauce.SauceContent;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Native right-click water and block-breaking conservation; never a sauce world fluid. */
@GameTestHolder(SauceContent.MOD)
@PrefixGameTestTemplate(false)
public final class KettleWorldGameTests {
    @GameTest(template="empty",timeoutTicks=25)
    public static void realWaterBucketReturnsVanillaBucketImmediately(GameTestHelper h) {
        BlockPos p=h.absolutePos(new BlockPos(2,2,2));
        h.getLevel().setBlock(p.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
        h.getLevel().setBlock(p,KettleContent.KETTLE.get().defaultBlockState(),3);
        KettleBlockEntity kettle=(KettleBlockEntity)h.getLevel().getBlockEntity(p);
        var player=FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"SauceWater"));
        player.setPos(p.getX()+.5,p.getY()+.5,p.getZ()+.5);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET,1));
        var result=player.gameMode.useItemOn(player,h.getLevel(),player.getMainHandItem(),InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(p),Direction.UP,p,false));
        h.assertTrue(result.consumesAction() && player.getMainHandItem().is(Items.BUCKET),"real water bucket spent exactly once");
        h.assertTrue(kettle.water.getFluidAmount()==1000,"1000mB plain water tank filled");
        h.assertTrue(h.getLevel().getFluidState(p).isEmpty(),"no sauce world fluid created");
        h.succeed();
    }
}
