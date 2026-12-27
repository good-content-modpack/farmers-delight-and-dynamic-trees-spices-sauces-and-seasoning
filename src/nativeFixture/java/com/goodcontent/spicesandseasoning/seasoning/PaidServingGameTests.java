package com.goodcontent.spicesandseasoning.seasoning;

import com.goodcontent.spicesandseasoning.api.*;
import com.goodcontent.spicesandseasoning.runtime.*;
import com.illusivesoulworks.diet.api.DietApi;
import com.illusivesoulworks.diet.api.type.IDietTracker;
import com.illusivesoulworks.diet.common.capability.DietCapability;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.gametest.*;
import vectorwing.farmersdelight.common.block.PieBlock;
import vectorwing.farmersdelight.common.registry.*;

/** Real paid native interactions. No synthetic Finish/consume/HP call, direct placed
 * ledger injection, manual player tick, invulnerability write, or forced item completion.
 * Ordinary healing/Diet drain during animation remain allowed; payout observations use
 * the synchronous native Finish/Consume boundary, not a 34-tick absolute-HP oracle.
 */
@GameTestHolder("spices_and_seasoning")
@PrefixGameTestTemplate(false)
public final class PaidServingGameTests {
    private static final String SAUCE="hot_chilli_sauce";
    private static final double PER_MB=.016;
    @GameTest(template="empty",timeoutTicks=360)
    public static void paidCakeAllSevenFullHungerBitesConserveDose(GameTestHelper h) {
        withPlayer(h,f -> {
            h.assertTrue(SpiceCatalog.sauce(SAUCE).unitsPerMb()==PER_MB,"pinned hot sauce is16 units/1000mB");
            BlockPos pos=f.place(Blocks.CAKE,250,new BlockPos(4,2,4));
            double plain=SpiceApi.resolveUnits(f.player,new ItemStack(Items.CAKE));
            int mb=250;
            for(int left=7;left>0;left--) {
                int portion=mb/left;
                ledger(h,pos,left,mb);
                ItemStack preview=PlacedFoodAdapters.preview(h.getLevel(),pos,h.getLevel().getBlockState(pos),new ItemStack(Items.CAKE));
                h.assertTrue(SeasoningNbt.read(preview).orElseThrow().totalMb()==portion,"cake preview integer portion, no debit");
                ledger(h,pos,left,mb);
                f.observer.arm(plain/7+portion*PER_MB);
                h.assertTrue(f.click(pos).consumesAction(),"full hunger/saturation accepts actual paid cake bite");
                f.observer.completed(); mb-=portion;
                ledger(h,pos,left-1,mb);
                h.assertTrue(PlacedFoodAdapters.remaining(h.getLevel().getBlockState(pos))==left-1,"exactly one native cake bite removed");
                h.assertTrue(f.player.getFoodData().getFoodLevel()==20 && f.player.getFoodData().getSaturationLevel()==20,"native cake keeps existing food caps");
            }
            h.assertTrue(mb==0 && h.getLevel().getBlockState(pos).isAir(),"all250mB paid once and cake removed");
            h.assertTrue(f.observer.finishes==7 && f.observer.hits==7,"seven native completed bites, seven native Spice hurts");
            near(h,f.observer.completedUnits,plain+4,"whole cake conserves intrinsic and sauce units");
            f.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=360)
    public static void paidCandleCakeKeepsLedgerThroughDecorationAndStalePreview(GameTestHelper h) {
        withPlayer(h,f -> {
            BlockPos pos=f.place(Blocks.CAKE,250,new BlockPos(4,2,4));
            var intact=h.getLevel().getBlockState(pos);
            f.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.CANDLE));
            h.assertTrue(f.click(pos).consumesAction() && h.getLevel().getBlockState(pos).is(Blocks.CANDLE_CAKE),"native candle application");
            ledger(h,pos,7,250);
            h.getLevel().setBlockAndUpdate(pos,intact);
            ledger(h,pos,7,250);
            f.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.CANDLE));
            h.assertTrue(f.click(pos).consumesAction() && h.getLevel().getBlockState(pos).is(Blocks.CANDLE_CAKE),"native redecoration");
            f.player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            double plain=SpiceApi.resolveUnits(f.player,new ItemStack(Items.CAKE));
            f.observer.arm(plain/7+35*PER_MB);
            h.assertTrue(f.click(pos).consumesAction(),"candle cake delegates a real paid bite");
            f.observer.completed();
            var bitten=h.getLevel().getBlockState(pos);
            h.assertTrue(bitten.is(Blocks.CAKE) && bitten.getValue(CakeBlock.BITES)==1,"native first bite removed the candle");
            var stale=PlacedFoodAdapters.preview(h.getLevel(),pos,intact,new ItemStack(Items.CAKE));
            h.assertTrue(SeasoningNbt.read(stale).orElseThrow().totalMb()==0,"stale seven-portion preview returns no dose");
            ledger(h,pos,6,215);
            var now=PlacedFoodAdapters.preview(h.getLevel(),pos,bitten,new ItemStack(Items.CAKE));
            h.assertTrue(SeasoningNbt.read(now).orElseThrow().totalMb()==35,"canonical six-portion preview still sees paid seasoning");
            var saved=PlacedSeasoningData.get(h.getLevel()).save(new CompoundTag());
            h.assertTrue(PlacedSeasoningData.load(saved).find(pos,bitten,6).orElseThrow().dose().totalMb()==215,"paid remainder round-trips");
            f.succeed();
        });
    }

    @GameTest(template="empty",timeoutTicks=360)
    public static void paidPieFullHungerBitesAndKnifeExtraction(GameTestHelper h) {
        withPlayer(h,f -> {
            Block block=ModBlocks.APPLE_PIE.get(); PieBlock pie=(PieBlock)block;
            BlockPos pos=f.place(block,250,new BlockPos(4,2,4)); int count=pie.getMaxBites(),mb=250;
            h.assertTrue(count==4,"pinned native pie has four portions");
            double intrinsic=SpiceApi.resolveUnits(f.player,pie.getPieSliceItem());
            for(int left=count;left>0;left--) {
                int portion=mb/left; ledger(h,pos,left,mb); f.observer.arm(intrinsic+portion*PER_MB);
                h.assertTrue(f.click(pos).consumesAction(),"actual paid pie bite at both native food caps");
                f.observer.completed(); mb-=portion; ledger(h,pos,left-1,mb);
                h.assertTrue(PlacedFoodAdapters.remaining(h.getLevel().getBlockState(pos))==left-1,"native pie removes one bite");
            }
            h.assertTrue(h.getLevel().getBlockState(pos).isAir(),"last native pie bite removes block");
            near(h,f.observer.completedUnits,count*intrinsic+4,"full pie conserves intrinsic and sauce units");
            BlockPos cut=f.place(block,100,new BlockPos(9,2,4));
            f.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.IRON_KNIFE.get()));
            double health=f.player.getHealth(); var diet=Map.copyOf(f.tracker.getValues()); int hits=f.observer.hits,finishes=f.observer.finishes;
            for(int left=count;left>0;left--) {
                h.assertTrue(f.click(cut).consumesAction(),"real tagged knife extracts one native pie slice");
                ledger(h,cut,left-1,25*(left-1));
            }
            List<ItemEntity> drops=h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(cut).inflate(1),e -> e.getItem().is(pie.getPieSliceItem().getItem()));
            int items=0,total=0;
            for(var drop:drops) { items+=drop.getItem().getCount(); total+=drop.getItem().getCount()*SeasoningNbt.read(drop.getItem()).orElseThrow().totalMb(); }
            h.assertTrue(items==4 && total==100,"native knife drops four exact slices, conserving100mB");
            near(h,f.player.getHealth(),health,"extraction is not eating and never charges HP");
            h.assertTrue(diet.equals(f.tracker.getValues()),"knife extraction changes no nutrition group");
            h.assertTrue(f.observer.hits==hits && f.observer.finishes==finishes,"knife extraction emits no paid-completion/hurt");
            f.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=360)
    public static void paidFeastFourNaturalUsesReturnExactlyOneBowl(GameTestHelper h) {
        withPlayer(h,f -> {
            BlockPos pos=f.place(ModBlocks.ROAST_CHICKEN_BLOCK.get(),250,new BlockPos(4,2,4));
            h.assertTrue(PlacedFoodAdapters.remaining(h.getLevel().getBlockState(pos))==4,"pinned feast has four native servings");
            f.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BOWL));
            feast(f,pos,4,250);
        });
    }
    private static void feast(Fixture f,BlockPos pos,int left,int mb) {
        GameTestHelper h=f.helper;
        if(left==0) {
            ledger(h,pos,0,0);
            h.assertTrue(f.observer.finishes==4 && f.observer.hits==4,"four real completed feast portions, exactly four hurts");
            h.assertTrue(f.player.getMainHandItem().is(Items.BOWL) && f.player.getMainHandItem().getCount()==1 && f.player.getInventory().countItem(Items.BOWL)==1,"same single bowl returned without multiplication");
            f.succeed(); return;
        }
        ledger(h,pos,left,mb); int portion=mb/left;
        float health=f.player.getHealth(); var diet=Map.copyOf(f.tracker.getValues()); int finishes=f.observer.finishes,hits=f.observer.hits;
        h.assertTrue(f.player.getMainHandItem().is(Items.BOWL) && f.player.getMainHandItem().getCount()==1,"exactly one vessel offered");
        h.assertTrue(f.click(pos).consumesAction(),"actual bowl/feast transaction accepted");
        ItemStack serving=f.player.getMainHandItem();
        h.assertTrue(!serving.is(Items.BOWL) && serving.getCount()==1 && SeasoningNbt.read(serving).orElseThrow().totalMb()==portion,"one vessel becomes one correctly seasoned native plate");
        ledger(h,pos,left-1,mb-portion);
        near(h,f.player.getHealth(),health,"feast extraction alone has no HP cost");
        h.assertTrue(diet.equals(f.tracker.getValues()),"feast extraction changes no nutrition group");
        h.assertTrue(f.observer.finishes==finishes && f.observer.hits==hits,"no synthetic completion on extraction");
        // Inspect an unseasoned copy only to prove the original food/group result is preserved.
        ItemStack plain=serving.copy(); plain.removeTagKey(SeasoningNbt.KEY);
        var original=DietApi.getInstance().get(f.player,plain).get(); var seasoned=DietApi.getInstance().get(f.player,serving).get();
        h.assertTrue(original.equals(seasoned),"seasoned plate retains the complete plain nutrition result");
        double units=SpiceApi.resolveUnits(f.player,plain)+portion*PER_MB;
        f.player.getFoodData().setFoodLevel(20); f.player.getFoodData().setSaturation(20); f.observer.arm(units);
        serving.use(h.getLevel(),f.player,InteractionHand.MAIN_HAND);
        h.assertTrue(f.player.isUsingItem(),"seasoned native plate starts actual use at full hunger/saturation");
        f.after(serving.getUseDuration()+2L,() -> {
            h.assertTrue(!f.player.isUsingItem(),"real registered connection ticks completed native use"); f.observer.completed();
            h.assertTrue(f.player.getMainHandItem().is(Items.BOWL) && f.player.getMainHandItem().getCount()==1,"native completed plate returns exactly one bowl");
            feast(f,pos,left-1,mb-portion);
        });
    }
    private static void ledger(GameTestHelper h,BlockPos pos,int expectedRemaining,int expectedMb) {
        // Inspect serialized rows, including any stale entries that a read-only lookup hides.
        ListTag rows=PlacedSeasoningData.get(h.getLevel()).save(new CompoundTag()).getList("entries",Tag.TAG_COMPOUND);
        int matches=0;
        for(int i=0;i<rows.size();i++) {
            CompoundTag row=rows.getCompound(i); if(row.getLong("pos")!=pos.asLong()) continue; matches++;
            h.assertTrue(row.getInt("remaining")==expectedRemaining,"stored remaining native portion count");
            h.assertTrue(SeasoningNbt.decode(row.getCompound("dose")).orElseThrow().totalMb()==expectedMb,"stored integer sauce volume conserved");
        }
        h.assertTrue(matches==(expectedRemaining==0 ? 0 : 1),"exactly one live ledger row, no stale/duplicate final row");
    }
    private static void near(GameTestHelper h,double actual,double expected,String description) {
        h.assertTrue(Math.abs(actual-expected)<.00002,description+": expected="+expected+", actual="+actual);
    }
    private static void withPlayer(GameTestHelper h,Consumer<Fixture> test) {
        Fixture f=new Fixture(h);
        f.guard(() -> {
            f.join();
            h.runAtTickTime(340,() -> f.guard(() -> { throw new AssertionError("paid-serving fixture deadline"); }));
            f.after(65,() -> {
                DamageSource source=new DamageSource(h.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SpiceRuntime.CONSUMPTION));
                h.assertTrue(f.player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL && !f.player.isInvulnerableTo(source),"real survival player naturally left native spawn protection");
                f.tracker.initSuite();
                h.assertTrue(f.tracker.getValues().size()==5 && !f.tracker.getValues().containsKey("spice"),"five Diet groups, no Spice meter");
                f.player.getFoodData().setFoodLevel(20); f.player.getFoodData().setSaturation(20);
                // Let native Diet observe the cap before the first bite, not the fixture's 10 -> 20 setup change.
                f.after(2,() -> test.accept(f));
            });
        });
    }
    private static final class Fixture {
        final GameTestHelper helper; final ServerPlayer player; final Connection connection; final EmbeddedChannel channel; final BoundaryObserver observer; IDietTracker tracker; boolean closed;
        Fixture(GameTestHelper h) {
            helper=h; player=new ServerPlayer(h.getLevel().getServer(),h.getLevel(),new GameProfile(UUID.randomUUID(),"spice-serving"));
            connection=new Connection(PacketFlow.SERVERBOUND); channel=new EmbeddedChannel(connection); observer=new BoundaryObserver(this);
        }
        void join() {
            player.server.getPlayerList().placeNewPlayer(connection,player);
            helper.assertTrue(!player.server.getConnection().getConnections().contains(connection),"connection never double registered");
            player.server.getConnection().getConnections().add(connection); player.setGameMode(GameType.SURVIVAL); player.setNoGravity(true);
            BlockPos pos=helper.absolutePos(new BlockPos(1,2,1)); player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            player.getInventory().clearContent(); player.setHealth(player.getMaxHealth()); player.getFoodData().setFoodLevel(10); player.getFoodData().setSaturation(0);
            tracker=DietCapability.get(player).orElseThrow(() -> new AssertionError("real attached Diet capability required")); MinecraftForge.EVENT_BUS.register(observer);
        }
        BlockPos place(Block food,int mb,BlockPos local) {
            BlockPos pos=helper.absolutePos(local); helper.getLevel().setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
            ItemStack item=new ItemStack(food.asItem()); SeasoningNbt.write(item,com.goodcontent.spicesandseasoning.sauce.NativeSauces.dose(SAUCE,mb)); player.setItemInHand(InteractionHand.MAIN_HAND,item);
            helper.assertTrue(click(pos.below()).consumesAction(),"actual survival BlockItem placement accepted");
            helper.assertTrue(helper.getLevel().getBlockState(pos).is(food) && player.getMainHandItem().isEmpty(),"one physical whole food paid for native placement");
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY); ledger(helper,pos,PlacedFoodAdapters.remaining(helper.getLevel().getBlockState(pos)),mb); return pos;
        }
        InteractionResult click(BlockPos pos) {
            player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+2.5);
            return player.gameMode.useItemOn(player,helper.getLevel(),player.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
        }
        void after(long delay,Runnable action) { helper.runAfterDelay(delay,() -> guard(action)); }
        void guard(Runnable action) {
            if(closed) return;
            try { action.run(); } catch(Throwable failure) { try { cleanup(); } catch(Throwable cleanup) { failure.addSuppressed(cleanup); } failure.printStackTrace(); helper.fail(failure.toString()); }
        }
        void succeed() { cleanup(); helper.succeed(); }
        void cleanup() {
            if(closed) return; closed=true;
            try { MinecraftForge.EVENT_BUS.unregister(observer); }
            finally {
                try { player.server.getConnection().getConnections().remove(connection); if(player.server.getPlayerList().getPlayers().contains(player)) player.server.getPlayerList().remove(player); }
                finally { try { player.discard(); } finally { channel.finishAndReleaseAll(); } }
            }
        }
    }
    /** Observation only; never changes/cancels an event, timer, food, HP or Diet value. */
    public static final class BoundaryObserver {
        final Fixture fixture; int finishes,hits,startFinishes,startHits; double expected,healthBefore=Double.NaN,completedUnits; boolean armed;
        Map<String,Float> dietBefore;
        BoundaryObserver(Fixture f) { fixture=f; }
        void arm(double units) {
            fixture.helper.assertTrue(!armed,"previous paid boundary completed"); expected=units; healthBefore=Double.NaN; startFinishes=finishes; startHits=hits; armed=true;
            dietBefore=Map.copyOf(fixture.tracker.getValues());
        }
        @SubscribeEvent(priority=EventPriority.HIGHEST) public void finishing(LivingEntityUseItemEvent.Finish event) {
            if(event.getEntity()==fixture.player && armed) healthBefore=fixture.player.getHealth();
        }
        @SubscribeEvent public void damage(LivingHurtEvent event) {
            if(event.getEntity()==fixture.player && SpiceRuntime.isConsumption(event.getSource())) {
                hits++; fixture.helper.assertTrue(event.getSource().getEntity()==null && event.getSource().getDirectEntity()==null,"paid Spice source has no attacker");
                if(armed) near(fixture.helper,event.getAmount(),SpiceRuntimeConfig.hpCost(expected),"one native HP charge uses exact portion units");
            }
        }
        @SubscribeEvent(priority=EventPriority.LOWEST) public void finished(LivingEntityUseItemEvent.Finish event) {
            if(event.getEntity()!=fixture.player) return; finishes++;
            fixture.helper.assertTrue(armed,"native completion belongs to exactly one expected physical serving");
            double units=SpiceApi.resolveUnits(fixture.player,event.getItem());
            near(fixture.helper,units,expected,"actual native Finish carries exact scoped serving units");
            completedUnits+=units;
            near(fixture.helper,healthBefore-fixture.player.getHealth(),SpiceRuntimeConfig.hpCost(expected),"paid native boundary HP delta, independent of earlier ordinary healing");
            fixture.helper.assertTrue(dietBefore.equals(fixture.tracker.getValues()),"full-hunger serving charges Spice HP without a Diet gain");
        }
        void completed() {
            fixture.helper.assertTrue(armed && finishes==startFinishes+1 && hits==startHits+1,"one native Finish and one native hurt per paid portion");
            fixture.helper.assertTrue(ServingContext.currentOr(ItemStack.EMPTY).isEmpty(),"synchronous serving context never leaks after actual transaction"); armed=false;
        }
    }
}
