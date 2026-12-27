package com.goodcontent.spicesandseasoning.kettle;

import com.goodcontent.spicesandseasoning.cultivation.CultivationContent;
import com.goodcontent.spicesandseasoning.sauce.SauceBottleItem;
import com.goodcontent.spicesandseasoning.sauce.SauceContent;
import com.goodcontent.spicesandseasoning.seasoning.SeasoningNbt;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Real Forge block entity + Minecraft ticking; no pretend fluid sauce or direct fake product. */
@GameTestHolder(SauceContent.MOD)
@PrefixGameTestTemplate(false)
public final class KettleGameTests {
    private static KettleBlockEntity setup(GameTestHelper h, boolean heat) {
        BlockPos pos = h.absolutePos(new BlockPos(2,2,2));
        h.getLevel().setBlock(pos.below(), heat ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.STONE.defaultBlockState(), 3);
        h.getLevel().setBlock(pos, KettleContent.KETTLE.get().defaultBlockState(), 3);
        KettleBlockEntity kettle = (KettleBlockEntity) h.getLevel().getBlockEntity(pos);
        kettle.inventory.setStackInSlot(0, new ItemStack(CultivationContent.item("chilli"), 4));
        kettle.inventory.setStackInSlot(6, new ItemStack(Items.GLASS_BOTTLE, 8));
        kettle.water.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
        return kettle;
    }
    @GameTest(template="empty",timeoutTicks=12)
    public static void noFluidCapabilityAndMissingTagCannotFill(GameTestHelper h) {
        var kettle = setup(h, false);
        h.assertTrue(!kettle.getCapability(ForgeCapabilities.FLUID_HANDLER).isPresent(),"manual block exposes no fluid capability");
        h.assertTrue(!kettle.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent(),"manual block exposes no item capability");
        h.assertTrue(SauceBottleItem.read(new ItemStack(SauceContent.BOTTLE.get())).isEmpty(),"uninitialized bottle is invalid");
        h.assertTrue(!kettle.inventory.isItemValid(1,new ItemStack(Items.CARROT)),"unrecognized ingredient rejected");
        ItemStack tagged = new ItemStack(CultivationContent.item("chilli")); tagged.getOrCreateTag().putInt("stray",1);
        h.assertTrue(!kettle.inventory.isItemValid(1,tagged),"metadata ingredient rejected");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=30)
    public static void dedicatedServerCanBuildSauceBottleTooltip(GameTestHelper h) {
        var value = SauceBottleItem.full(com.goodcontent.spicesandseasoning.sauce.NativeSauces.named("chilli_sauce"), 1);
        var lines = value.getTooltipLines(null, net.minecraft.world.item.TooltipFlag.Default.NORMAL);
        h.assertTrue(lines.stream().anyMatch(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                && text.getKey().equals("tooltip.spices_and_seasoning.sauce_bottle.splashes")),
                "dedicated tooltip retains common bottle detail without client classes");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=1250)
    public static void reservedInputsPauseAndFinishExactlyOnce(GameTestHelper h) {
        var kettle = setup(h, false);
        h.assertTrue(kettle.reserve(),"atomic start requires ingredients+four glass+1000 water");
        h.assertTrue(kettle.water.isEmpty() && kettle.inventory.getStackInSlot(6).getCount()==4
                && kettle.inventory.getStackInSlot(0).isEmpty(),"physical inputs reserved at start");
        h.assertTrue(kettle.batch().ingredients().get(0).getCount()==4,"escrow captures four roots");
        h.runAtTickTime(20, () -> {
            h.assertTrue(kettle.batch().progress()==0,"unheated work paused");
            h.getLevel().setBlock(kettle.getBlockPos().below(), Blocks.MAGMA_BLOCK.defaultBlockState(),3);
        });
        h.runAtTickTime(1225, () -> {
            h.assertTrue(kettle.batch()==null,"finished transferred exactly once");
            ItemStack product = kettle.inventory.getStackInSlot(7);
            h.assertTrue(product.getCount()==4 && SauceBottleItem.read(product).orElseThrow().remainingDoses()==5,
                    "four full identical bottles");
            h.assertTrue(kettle.inventory.getStackInSlot(6).getCount()==4 && kettle.water.isEmpty(),"leftover bottles and paid water exact");
            h.assertTrue(!product.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).isPresent(),"product has no sauce fluid capability");
            h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void earlyReleaseAndServerTickGate(GameTestHelper h) {
        var kettle = setup(h, false);
        var player = FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"StirGate"));
        player.setPos(kettle.getBlockPos().getX()+.5,kettle.getBlockPos().getY()+.5,kettle.getBlockPos().getZ()+.5);
        player.containerMenu = new KettleMenu(5,player.getInventory(),kettle,kettle.data);
        kettle.stir(player,0);
        for (int i=0;i<100;i++) kettle.stir(player,1);
        h.assertTrue(kettle.batch()==null,"100 duplicate packets in one tick do not start");
        h.runAtTickTime(5, () -> { kettle.stir(player,2); h.assertTrue(kettle.batch()==null,"early release does not reserve"); });
        h.runAtTickTime(7, () -> kettle.stir(player,0));
        for (int tick=8;tick<=29;tick++) {
            final int current=tick;
            h.runAtTickTime(tick, () -> { if (current % 3 != 0) kettle.stir(player,1); });
        }
        h.runAtTickTime(32, () -> {
            h.assertTrue(kettle.batch()!=null,"jitter-tolerant sustained hold starts once after real server ticks");
            h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=30)
    public static void stirDoesNotPayInputsSubstitutedBySecondViewer(GameTestHelper h) {
        var kettle = setup(h, false);
        var level = h.getLevel();
        var actor = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "StirOwner"));
        var other = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "StirEditor"));
        var pos = kettle.getBlockPos();
        for (var player : new net.minecraftforge.common.util.FakePlayer[]{actor, other}) {
            player.setPos(pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5);
            player.containerMenu = new KettleMenu(6, player.getInventory(), kettle, kettle.data);
        }
        kettle.stir(actor, 0);
        KettleBlockEntity.tick(level, pos, level.getBlockState(pos), kettle);
        h.assertTrue(kettle.data.get(3) == 1, "first viewer established a valid hold");
        other.containerMenu.setCarried(new ItemStack(CultivationContent.item("garlic"), 4));
        other.containerMenu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, other);
        h.assertTrue(kettle.canStart() && kettle.inventory.getStackInSlot(0).is(CultivationContent.item("garlic")), "second viewer supplied another valid recipe");
        kettle.stir(actor, 1);
        h.assertTrue(kettle.data.get(3) == 0 && kettle.batch() == null && kettle.water.getFluidAmount() == 1000,
                "holding input snapshot cancels without debiting the substituted ingredients");
        var tagged = new ItemStack(Items.GLASS_BOTTLE, 4); tagged.getOrCreateTag().putString("reserved", "keep");
        kettle.inventory.setStackInSlot(6, tagged);
        h.assertTrue(!kettle.reserve() && ItemStack.matches(kettle.inventory.getStackInSlot(6), tagged), "tagged bottle escrow is refused before mutation");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=30)
    public static void savedEscrowAndBreakRefund(GameTestHelper h) {
        var kettle = setup(h,false);
        h.assertTrue(kettle.reserve(),"reserve");
        var original = kettle.saveWithoutMetadata();
        kettle.load(original.copy());
        h.assertTrue(kettle.batch()!=null && kettle.batch().progress()==0,"saved escrow survives native block entity NBT roundtrip");
        var drops = kettle.salvage();
        int roots=0,bottles=0,water=0;
        for (ItemStack stack : drops) {
            if (stack.is(CultivationContent.item("chilli"))) roots+=stack.getCount();
            if (stack.is(Items.GLASS_BOTTLE)) bottles+=stack.getCount();
            if (stack.is(KettleContent.RECOVERY.get())) water+=RecoveryFlaskItem.water(stack);
        }
        h.assertTrue(roots==4 && bottles==8 && water==1000,"cancel refunds all reserved+unreserved physical resources");
        h.assertTrue(kettle.salvage().isEmpty(),"repeat salvage cannot duplicate");
        h.succeed();
    }
}
